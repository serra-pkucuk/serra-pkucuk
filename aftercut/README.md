# Aftercut

**An EEPROM flight recorder for an ATmega328P.** If power disappears halfway through a write, which samples can still be trusted? Aftercut logs ADC0 once a second and scans the journal on boot before streaming the surviving records over UART.

## Try it without a board

From this directory, with a C11 compiler and Make:

```sh
make test
make demo > build/trace.csv
```

The host harness implements byte storage in RAM. It can refuse writes at any byte boundary. The demo injects a spike, a constant signal, a reboot and a corrupt bit in sample 37. The export skips 37. [TraceScope](../tracescope) shows the gap at the next readable sample.

## Run the AVR build

Install avr-gcc, avr-libc, AVR binutils and simavr. Use a 16 MHz ATmega328P target.

```sh
make firmware
make sim
```

Stop the simulator with Ctrl+C. The firmware uses Timer1 in CTC mode, AVcc as reference, ADC0 as a 10-bit input and UART TX at 9600 8N1. With no simulated input the ADC produced zeros. Each boot emits one CSV header, recovered history, then live records. Capture one boot per file to avoid replay duplicates. Seconds count from the start of live acquisition after the dump. The first successful write of each session sets boot to 1.

**Storage notice** — The firmware uses the entire 1 KiB EEPROM. Use a dedicated target with no data to preserve. One write per second is a short bench demo. Continuous logging needs a wear budget, a lower rate or different storage.

## Recovery protocol

| Bytes | Field |
| --- | --- |
| 0 | Commit marker, 0xA5 when complete |
| 1 | Format version 1 |
| 2–5 | Unsigned sequence number |
| 6–9 | Session seconds |
| 10–11 | ADC count |
| 12–13 | First-sample flag and reserved byte |
| 14–15 | CRC-16/CCITT-FALSE over bytes 1–13 |

Multibyte fields are little-endian. There are 64 slots. Each append clears the destination marker, writes the payload and CRC, then commits the marker last. Recovery checks the marker, version, CRC and slot index. It finds the newest sequence with modular arithmetic, so the transition from 4294967295 to 0 is valid. No separate write pointer needs frequent updates.

A cut during reuse can sacrifice the oldest slot. The other 63 records remain intact in the byte-boundary fault model. A CRC cannot catch every possible corruption. Real brownouts, torn physical bytes, timing and endurance require hardware tests.

## Reproducible checks

- Four starting states × 18 cut positions cover an empty journal, partial journal, reused slots and sequence wrap. Each case checks recovery and a subsequent append.
- Flip each of the newest record’s 128 bits separately and check fallback to its predecessor.
- Cross-compiled with avr-gcc 14.2 at -Os. avr-size reported 1,924 bytes of text, 40 bytes of initialized data and 0 bytes of BSS. Stack usage is separate.
- UART output verified in simavr. Physical hardware remains untested.
