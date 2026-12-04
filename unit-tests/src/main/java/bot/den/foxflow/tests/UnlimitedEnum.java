package bot.den.foxflow.tests;

import bot.den.foxflow.StateMachine;

/**
 * This class was added because all of our enums implemented something to limit their transitions, and we need to test
 * what an enum state machine looks like with no limits.
 */
@StateMachine
public enum UnlimitedEnum {
    A, B, C
}
