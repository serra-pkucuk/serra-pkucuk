#ifndef JOURNAL_H
#define JOURNAL_H
#include <stdint.h>
#include <stdbool.h>

enum { SLOTS = 64, WIDTH = 16 };
typedef struct {
    uint32_t seq, seconds;
    uint16_t adc;
    bool boot;
} Sample;

typedef struct {
    uint8_t (*read)(uint16_t address);
    bool (*write)(uint16_t address, uint8_t value);
} Storage;

typedef struct {
    Storage io;
    uint32_t next;
} Journal;

Journal recover(Storage io);
bool append(Journal *j, uint32_t seconds, uint16_t adc, bool boot);
bool lookup(const Journal *j, uint32_t seq, Sample *out);
void dump(const Journal *j, void (*emit)(const Sample *));
#endif
