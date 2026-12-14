#include "journal.h"

enum { MAGIC = 0xa5, VERSION = 1 };

static uint16_t crc16(const uint8_t *data, uint8_t n) {
    uint16_t crc = 0xffff;
    while (n--) {
        crc ^= (uint16_t)*data++ << 8;
        for (int bit = 0; bit < 8; ++bit)
            crc = (uint16_t)((crc << 1) ^ ((crc & 0x8000) ? 0x1021 : 0));
    }
    return crc;
}

static void pack(uint8_t *p, uint32_t value, int bytes) {
    while (bytes--) {
        *p++ = (uint8_t)value;
        value >>= 8;
    }
}

static uint32_t unpack(const uint8_t *p, int bytes) {
    uint32_t value = 0;
    while (bytes) value = (value << 8) | p[--bytes];
    return value;
}

static bool decode(Storage io, uint8_t slot, Sample *out) {
    uint16_t base = slot * WIDTH;
    uint8_t b[WIDTH];
    if (io.read(base) != MAGIC) return false;
    for (int k = 1; k < WIDTH; ++k) b[k] = io.read(base + k);
    if (b[1] != VERSION || crc16(b + 1, 13) != unpack(b + 14, 2)) return false;
    Sample s = {unpack(b + 2, 4), unpack(b + 6, 4), unpack(b + 10, 2), b[12] != 0};
    if (s.seq % SLOTS != slot || s.adc > 1023) return false;
    *out = s;
    return true;
}

Journal recover(Storage io) {
    Journal j = {io, 0};
    bool found = false;
    for (int i = 0; i < SLOTS; ++i) {
        Sample s;
        if (!decode(io, i, &s)) continue;
        // Sequence numbers in a live ring are less than half a cycle apart.
        if (!found || s.seq - j.next < UINT32_C(0x80000000)) {
            j.next = s.seq + 1;
            found = true;
        }
    }
    return j;
}

bool append(Journal *j, uint32_t seconds, uint16_t adc, bool boot) {
    if (adc > 1023) return false;
    uint16_t base = (j->next % SLOTS) * WIDTH;
    uint8_t b[WIDTH] = {0, VERSION};
    pack(b + 2, j->next, 4);
    pack(b + 6, seconds, 4);
    pack(b + 10, adc, 2);
    b[12] = boot;
    pack(b + 14, crc16(b + 1, 13), 2);
    // Invalidate the outgoing record before overwriting any payload bytes.
    for (int i = 0; i < WIDTH; ++i)
        if (!j->io.write(base + i, b[i])) return false;
    if (!j->io.write(base, MAGIC)) return false;
    ++j->next;
    return true;
}

bool lookup(const Journal *j, uint32_t seq, Sample *out) {
    return decode(j->io, seq % SLOTS, out) && out->seq == seq;
}

void dump(const Journal *j, void (*emit)(const Sample *)) {
    for (int age = SLOTS; age > 0; --age) {
        Sample s;
        if (lookup(j, j->next - age, &s)) emit(&s);
    }
}
