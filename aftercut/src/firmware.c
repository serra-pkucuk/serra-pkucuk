#include "journal.h"
#include <avr/eeprom.h>
#include <avr/io.h>
#include <stdlib.h>

_Static_assert(E2END + 1 >= SLOTS * WIDTH, "EEPROM too small");

static uint8_t read_byte(uint16_t addr) {
    return eeprom_read_byte((const uint8_t *)(uintptr_t)addr);
}

static bool write_byte(uint16_t addr, uint8_t value) {
    eeprom_update_byte((uint8_t *)(uintptr_t)addr, value);
    eeprom_busy_wait();
    return read_byte(addr) == value;
}

static void send_text(const char *p) {
    while (*p) {
        while (!(UCSR0A & _BV(UDRE0))) {}
        UDR0 = *p++;
    }
}

static void number(uint32_t n) {
    char digits[11];
    send_text(ultoa(n, digits, 10));
}

static void emit(const Sample *s) {
    number(s->seq);
    send_text(",");
    number(s->seconds);
    send_text(",");
    number(s->adc);
    send_text(s->boot ? ",1\r\n" : ",0\r\n");
}

int main(void) {
    UBRR0 = 103; // 9600 baud at 16 MHz
    UCSR0B = _BV(TXEN0);
    UCSR0C = _BV(UCSZ01) | _BV(UCSZ00);
    ADMUX = _BV(REFS0); // ADC0, AVcc reference
    ADCSRA = _BV(ADEN) | _BV(ADPS2) | _BV(ADPS1) | _BV(ADPS0);
    Journal j = recover((Storage){read_byte, write_byte});
    send_text("seq,seconds,adc,boot\r\n");
    dump(&j, emit);
    OCR1A = 15624;
    TCCR1B = _BV(WGM12) | _BV(CS12) | _BV(CS10);
    uint32_t seconds = 0;
    bool first = true;
    for (;;) {
        ADCSRA |= _BV(ADSC);
        while (ADCSRA & _BV(ADSC)) {}
        uint16_t value = ADC;
        if (append(&j, seconds, value, first)) {
            Sample s = {j.next - 1, seconds, value, first};
            emit(&s);
            first = false;
        }
        while (!(TIFR1 & _BV(OCF1A))) {}
        TIFR1 = _BV(OCF1A);
        ++seconds;
    }
}
