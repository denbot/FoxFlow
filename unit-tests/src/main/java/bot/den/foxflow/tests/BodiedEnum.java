package bot.den.foxflow.tests;

import bot.den.foxflow.LimitsStateTransitions;
import bot.den.foxflow.StateMachine;

import java.util.Set;

@StateMachine
public enum BodiedEnum implements LimitsStateTransitions<BodiedEnum> {
    PLAIN,
    BODY {
        @Override
        public String toString() {
            return "body";
        }
    },
    OTHER;

    @Override
    public boolean canTransitionState(BodiedEnum newState) {
        return (switch (this) {
            case PLAIN, BODY -> Set.of(OTHER);
            case OTHER -> Set.of(PLAIN, BODY);
        }).contains(newState);
    }
}
