package bot.den.foxflow.exceptions;

public class InfiniteLoop extends RuntimeException {
    public InfiniteLoop(Object repeatedState) {
        super("Prevented an infinite loop by seeing state " + repeatedState + " twice in the same poll");
    }
}
