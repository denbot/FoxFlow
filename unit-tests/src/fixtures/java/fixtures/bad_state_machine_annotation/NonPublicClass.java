package fixtures.bad_state_machine_annotation;

import bot.den.foxflow.StateMachine;

// Ironically the NonPublicClass is the public one
public class NonPublicClass {
}

@StateMachine
enum MyEnum { A, B }