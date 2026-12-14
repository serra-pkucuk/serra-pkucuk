#include "journal.h"
#include <assert.h>
#include <stdio.h>
#include <string.h>

static uint8_t memory[SLOTS * WIDTH];
static int budget;
static uint8_t get(uint16_t addr) { return memory[addr]; }
static bool put(uint16_t addr, uint8_t v) {
    if (!budget) return false;
    --budget;
    memory[addr] = v;
    return true;
}
static const Storage io = {get, put};

static void power_cut(uint32_t start, int count) {
    memset(memory, 0xff, sizeof memory);
    Journal j = recover(io);
    assert(j.next == 0);
    j.next = start;
    budget = 5000;
    for (int i = 0; i < count; ++i) assert(append(&j, i, i, i == 0));
    uint8_t original[sizeof memory];
    memcpy(original, memory, sizeof memory);
    for (int cut = 0; cut <= WIDTH + 1; ++cut) {
        memcpy(memory, original, sizeof memory);
        Journal attempt = recover(io);
        assert(attempt.next == j.next);
        budget = cut;
        bool complete = cut == WIDTH + 1;
        assert(append(&attempt, 123456, 1023, true) == complete);
        Journal reset = recover(io);
        assert(reset.next == j.next + complete);
        Sample s;
        assert(lookup(&reset, j.next, &s) == complete);
        if (complete) assert(s.adc == 1023 && s.seconds == 123456 && s.boot);
        for (int age = 1; age <= count && age < SLOTS; ++age) {
            assert(lookup(&reset, j.next - age, &s));
            assert(s.adc == count - age);
        }
        budget = 17;
        assert(append(&reset, 0, 7, true));
        assert(recover(io).next == reset.next);
    }
}

static void row(const Sample *s) {
    printf("%lu,%lu,%u,%d\n", (unsigned long)s->seq, (unsigned long)s->seconds,
           (unsigned)s->adc, s->boot);
}

int main(int argc, char **argv) {
    if (argc == 1) {
        power_cut(0, 0);
        power_cut(0, 9);
        power_cut(0, 80);
        power_cut(UINT32_MAX - 31, 80);
        Sample s;
        Journal j = recover(io);
        assert(!append(&j, 0, 1024, false));
        unsigned base = ((j.next - 1) % SLOTS) * WIDTH;
        for (int bit = 0; bit < WIDTH * 8; ++bit) {
            memory[base + bit / 8] ^= 1u << (bit % 8);
            assert(!lookup(&j, j.next - 1, &s));
            assert(recover(io).next == j.next - 1);
            memory[base + bit / 8] ^= 1u << (bit % 8);
        }
        puts("PASS   72 write boundaries, 128 bit flips, sequence rollover");
        return 0;
    }
    if (strcmp(argv[1], "demo")) return 1;
    memset(memory, 0xff, sizeof memory);
    budget = 5000;
    Journal j = recover(io);
    for (int i = 0; i < 60; ++i) {
        int adc = 420 + (i * 17 % 43) + i;
        if (i == 12) adc = 904;
        if (i >= 22 && i <= 31) adc = 620;
        if (i == 43) j = recover(io);
        if (!append(&j, i < 43 ? i : i - 43, adc, i == 0 || i == 43)) return 1;
    }
    memory[37 * WIDTH + 10] ^= 1;
    puts("seq,seconds,adc,boot");
    dump(&j, row);
    return 0;
}
