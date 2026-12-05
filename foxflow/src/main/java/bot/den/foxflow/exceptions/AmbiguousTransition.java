package bot.den.foxflow.exceptions;

/**
 * Thrown during state machine polling when FoxFlow has multiple options to choose from when deciding what state to go
 * to. We check the MatchType before throwing this and try to only throw this during a MatchType of NONE.
 */
public class AmbiguousTransition extends RuntimeException {
    /**
     * @param fromState the state from which the ambiguous transition originates
     * @param newState the state that was being set up to transition to
     * @param incompatibleState the state that we were building up to be the new state
     */
    public AmbiguousTransition(Object fromState, Object newState, Object incompatibleState) {
        super("Cannot transition from " + fromState + " because " + incompatibleState + " can not cleanly merge with " + newState);
    }
}
