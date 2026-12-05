package fixtures.bad_state_machine_annotation;

import bot.den.foxflow.StateMachine;

public class InnerClass {
    @StateMachine
    public enum MyEnum {A, B}
}
