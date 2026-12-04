package bot.den.foxflow;

import bot.den.foxflow.exceptions.InvalidStateTransition;

/**
 * Base interface for types that validate state transitions.
 * <p>
 * Provides a default implementation that checks both state and type transition limits
 * if the implementing type also implements {@link LimitsStateTransitions} or {@link LimitsTypeTransitions}.
 *
 * @param <T> the type being transitioned
 */
public interface AttemptsTransitions<T> {
    /**
     * Attempts to transition to a new state, validating the transition if limits are defined.
     *
     * @param newState the state to transition to
     * @throws InvalidStateTransition if the transition is not allowed
     */
    default void attemptTransitionTo(T newState) throws InvalidStateTransition {
        var ourClass = this instanceof Enum<?> e ? e.getDeclaringClass() : this.getClass();
        var theirClass = newState instanceof Enum<?> e ? e.getDeclaringClass() : newState.getClass();
        boolean sameClass = ourClass.equals(theirClass);
        if(sameClass && this instanceof LimitsStateTransitions<T> lst && !lst.canTransitionState(newState)) {
            throw new InvalidStateTransition(this, newState);
        }

        if(! sameClass && this instanceof LimitsTypeTransitions<T> ltt && !ltt.canTransitionType(newState)) {
            throw new InvalidStateTransition(this, newState);
        }
    }
}
