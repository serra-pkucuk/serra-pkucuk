package tracescope;

public record Reading(long seq, long seconds, int adc, boolean boot) {
    public static final long MASK = 0xffff_ffffL;

    public Reading {
        if (seq < 0 || seq > MASK || seconds < 0 || seconds > MASK || adc < 0 || adc > 1023)
            throw new IllegalArgumentException("Value out of range");
    }

    public long distanceFrom(Reading previous) {
        return (seq - previous.seq) & MASK;
    }

    public boolean continues(Reading previous) {
        return !boot && distanceFrom(previous) == 1 && seconds == ((previous.seconds + 1) & MASK);
    }
}
