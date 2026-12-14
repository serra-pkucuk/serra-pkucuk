JAVAC ?= javac
JAVA ?= java
INPUT ?= examples/bench.csv
.PHONY: build test report run clean
build:
	@mkdir -p build
	@$(JAVAC) -encoding UTF-8 -d build src/tracescope/*.java
run: build
	@$(JAVA) -cp build tracescope.Main "$(INPUT)"
report: build
	@$(JAVA) -cp build tracescope.Main "$(INPUT)" --report
test: build
	@$(JAVAC) -encoding UTF-8 -cp build -d build test/Checks.java
	@$(JAVA) -ea -Djava.awt.headless=true -cp build tracescope.Checks
clean:
	rm -rf build
