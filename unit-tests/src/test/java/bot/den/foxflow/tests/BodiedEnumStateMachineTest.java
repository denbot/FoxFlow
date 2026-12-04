package bot.den.foxflow.tests;

import bot.den.foxflow.exceptions.InvalidStateTransition;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class BodiedEnumStateMachineTest {
    @Test
    void fixtureActuallyHasAnonymousSubclass() {
        // Guards the other tests: if this fails, they aren't testing what they claim to
        assertNotEquals(BodiedEnum.class, BodiedEnum.BODY.getClass());
        assertEquals(BodiedEnum.class, BodiedEnum.PLAIN.getClass());
    }

    @Test
    void stateLimitAppliesTransitioningToBodiedConstant() {
        assertThrows(InvalidStateTransition.class, () -> BodiedEnum.PLAIN.attemptTransitionTo(BodiedEnum.BODY));
    }

    @Test
    void stateLimitAppliesTransitioningFromBodiedConstant() {
        assertThrows(InvalidStateTransition.class, () -> BodiedEnum.BODY.attemptTransitionTo(BodiedEnum.PLAIN));
    }

    @Test
    void allowedTransitionsInvolvingBodiedConstantPass() {
        assertDoesNotThrow(() -> BodiedEnum.BODY.attemptTransitionTo(BodiedEnum.OTHER));
        assertDoesNotThrow(() -> BodiedEnum.OTHER.attemptTransitionTo(BodiedEnum.BODY));
    }

    @Test
    void machineRejectsBlockedTransition() {
        var machine = new BodiedEnumStateMachine(BodiedEnum.PLAIN);

        assertThrows(InvalidStateTransition.class, () -> machine.transitionTo(BodiedEnum.BODY));
        assertEquals(BodiedEnum.PLAIN, machine.currentState());
    }
}
