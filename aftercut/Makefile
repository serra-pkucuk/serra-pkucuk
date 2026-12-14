FLAGS = -std=c11 -Wall -Wextra -Werror -Isrc
.PHONY: test demo firmware sim clean
test: build/host
	@./build/host
demo: build/host
	@./build/host demo
build/host: tests/host.c src/journal.c src/journal.h
	@mkdir -p build
	@$(CC) $(FLAGS) -O2 src/journal.c tests/host.c -o $@
firmware: build/aftercut.elf
	avr-size $<
	avr-objcopy -O ihex -R .eeprom $< build/aftercut.hex
build/aftercut.elf: src/*.c src/journal.h
	mkdir -p build
	avr-gcc $(FLAGS) -Os -mmcu=atmega328p -DF_CPU=16000000UL src/*.c -o $@
sim: build/aftercut.elf
	simavr -m atmega328p -f 16000000 $<
clean:
	rm -rf build
