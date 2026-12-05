package bot.den.foxflow.tests;

import bot.den.foxflow.exceptions.AmbiguousTransitionSetup;
import bot.den.foxflow.exceptions.InfiniteLoop;
import bot.den.foxflow.exceptions.InvalidStateTransition;
import bot.den.foxflow.tests.BasicRecord.InnerEnum;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.wpilib.hardware.hal.HAL;
import org.wpilib.simulation.SimHooks;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

public class BasicRecordStateMachineTest {
    private BasicRecordStateMachine machine;

    @BeforeEach
    public void setup() {
        assertTrue(HAL.initialize());

        this.machine = new BasicRecordStateMachine(
                MultiStateEnum.A,
                BasicEnum.START,
                BasicRecord.InnerEnum.STAR
        );

        // Just for our timing tests, but it's a good thing to verify
        assertFalse(SimHooks.isTimingPaused());
    }

    @AfterEach
    public void cleanup() {
        Actions.reset();
    }

    @Test
    void canCreateStateMachine() {
        // Technically we create the machine in `setup`, but we do want to verify the state here

        var state = this.machine.currentState();
        assertEquals(MultiStateEnum.A, state.multiState());
        assertEquals(BasicEnum.START, state.basic());
        assertEquals(BasicRecord.InnerEnum.STAR, state.inner());
    }

    @Test
    void canTransitionGivenPartialSpecifiers() {
        this.machine.state(BasicEnum.START).to(BasicEnum.STATE_A).transitionAlways();

        // Verify nothing changed
        var state = this.machine.currentState();
        assertEquals(MultiStateEnum.A, state.multiState());
        assertEquals(BasicEnum.START, state.basic());
        assertEquals(BasicRecord.InnerEnum.STAR, state.inner());

        // Start the transitions
        this.machine.poll();

        // Verify the new state
        state = this.machine.currentState();
        assertEquals(MultiStateEnum.A, state.multiState());
        assertEquals(BasicEnum.STATE_A, state.basic());
        assertEquals(BasicRecord.InnerEnum.STAR, state.inner());
    }

    @Test
    void canTransitionDifferentComponentsUsingPartialSpecifiers() {
        this.machine.state(BasicEnum.START).to(MultiStateEnum.B).transitionAlways();

        // Verify nothing changed
        var state = this.machine.currentState();
        assertEquals(MultiStateEnum.A, state.multiState());
        assertEquals(BasicEnum.START, state.basic());
        assertEquals(BasicRecord.InnerEnum.STAR, state.inner());

        // Start the transitions
        this.machine.poll();

        // Verify the new state
        state = this.machine.currentState();
        assertEquals(MultiStateEnum.B, state.multiState());
        assertEquals(BasicEnum.START, state.basic());
        assertEquals(BasicRecord.InnerEnum.STAR, state.inner());
    }

    @Test
    void canLimitTransitionUsingMultipleSpecifiers() {
        // This shouldn't transition until the state has both of the required states
        this.machine
                .state(MultiStateEnum.B, BasicEnum.STATE_A)
                .to(BasicRecord.InnerEnum.CIRCLE)
                .transitionAlways();

        // No transition should occur here
        this.machine.poll();

        // Verify nothing changed
        var state = this.machine.currentState();
        assertEquals(MultiStateEnum.A, state.multiState());
        assertEquals(BasicEnum.START, state.basic());
        assertEquals(BasicRecord.InnerEnum.STAR, state.inner());

        // Force a transition for one part of the specifier
        this.machine.transitionTo(MultiStateEnum.B);

        // Verify our partial state change
        state = this.machine.currentState();
        assertEquals(MultiStateEnum.B, state.multiState());
        assertEquals(BasicEnum.START, state.basic());
        assertEquals(BasicRecord.InnerEnum.STAR, state.inner());

        // Force a transition for the other part of the specifier
        this.machine.transitionTo(BasicEnum.STATE_A);

        // Verify our partial state change
        state = this.machine.currentState();
        assertEquals(MultiStateEnum.B, state.multiState());
        assertEquals(BasicEnum.STATE_A, state.basic());
        assertEquals(BasicRecord.InnerEnum.STAR, state.inner());

        // Poll should now transition us to the final change
        this.machine.poll();

        // Verify the final change
        state = this.machine.currentState();
        assertEquals(MultiStateEnum.B, state.multiState());
        assertEquals(BasicEnum.STATE_A, state.basic());
        assertEquals(BasicRecord.InnerEnum.CIRCLE, state.inner());
    }

    @Test
    void whenWorksOnSubsetOfData() {
        final AtomicBoolean test = new AtomicBoolean(false);

        this.machine
                .state(BasicEnum.STATE_A)
                .to(BasicEnum.STATE_B)
                .transitionWhen(test::get);

        // Nothing should happen as our boolean isn't set AND we're not in the correct starting state
        this.machine.poll();
        assertEquals(BasicEnum.START, this.machine.currentState().basic());

        // Now let's try setting our trigger
        test.set(true);

        // Nothing should happen still as we aren't in the right starting spot
        this.machine.poll();
        assertEquals(BasicEnum.START, this.machine.currentState().basic());

        // Reset our flag and move the state over manually
        test.set(false);
        this.machine.transitionTo(BasicEnum.STATE_A);

        // Verify we've only moved to A, even after polling
        assertEquals(BasicEnum.STATE_A, this.machine.currentState().basic());
        this.machine.poll();
        assertEquals(BasicEnum.STATE_A, this.machine.currentState().basic());

        // One more time, let's set our trigger
        test.set(true);
        assertEquals(BasicEnum.STATE_A, this.machine.currentState().basic());

        // Polling should move it over
        this.machine.poll();
        assertEquals(BasicEnum.STATE_B, this.machine.currentState().basic());
    }

    @Test
    void addingANewSpecifierTransitionAlways() {
        this.machine
                .state(BasicEnum.STATE_A)
                .to(BasicEnum.STATE_B)
                .transitionAlways();

        // Nothing should happen yet
        this.machine.poll();
        assertEquals(BasicEnum.START, this.machine.currentState().basic());

        // Now we set up our transition from START -> STATE_A
        this.machine
                .state(BasicEnum.START)
                .to(BasicEnum.STATE_A)
                .transitionAlways();

        // This should transition once to A
        this.machine.poll();
        assertEquals(BasicEnum.STATE_A, this.machine.currentState().basic());

        // This should transition once more to B
        this.machine.poll();
        assertEquals(BasicEnum.STATE_B, this.machine.currentState().basic());
    }

    @Test
    void failLoudlyOnPartialRecordTransition() {
        // Set up failLoudly on a partial state match
        this.machine
                .state(BasicEnum.START)
                .to(BasicEnum.STATE_A)
                .failLoudly();

        // Force the transition and expect it to fail
        assertThrows(InvalidStateTransition.class,
                () -> this.machine.transitionTo(BasicEnum.STATE_A));
    }

    @Test
    void failLoudlyWithRunCommand() {
        final AtomicBoolean commandRan = new AtomicBoolean(false);

        // Set up transition with run command
        this.machine.state(BasicEnum.START).to(BasicEnum.STATE_A).transitionAlways();
        this.machine.state(BasicEnum.START).to(BasicEnum.STATE_A).run(Actions.runOnce(() -> commandRan.set(true)));

        // Set up failLoudly on the same transition
        this.machine
                .state(BasicEnum.START)
                .to(BasicEnum.STATE_A)
                .failLoudly();

        // Transition should fail
        assertThrows(InvalidStateTransition.class, this.machine::poll);

        // Command should not run when failLoudly prevents the transition
        assertFalse(commandRan.get());
    }

    @Test
    void independentTransitionsProcessInSamePoll() {
        // These are two transitions set up separately, but they are independent of each other and should move together
        this.machine.state(MultiStateEnum.A).to(MultiStateEnum.B).transitionAlways();
        this.machine.state(BasicEnum.START).to(BasicEnum.STATE_A).transitionAlways();

        this.machine.poll();

        // After a single poll, they both should match
        assertEquals(MultiStateEnum.B, this.machine.currentState().multiState());
        assertEquals(BasicEnum.STATE_A, this.machine.currentState().basic());
    }

    @Test
    void independentTransitionChoosesTheLargestStateToTransitionOn() {
        // These are two transitions set up separately, but specifying two states in the second qualifier means that one wins
        this.machine.state(MultiStateEnum.A).to(MultiStateEnum.B).transitionAlways();
        // Specify MultiStateEnum in the output so these two transitions aren't compatible
        this.machine.state(MultiStateEnum.A, BasicEnum.START).to(MultiStateEnum.C, BasicEnum.STATE_A).transitionAlways();

        this.machine.poll();

        // After a single poll, only the one should have moved
        assertEquals(MultiStateEnum.C, this.machine.currentState().multiState());
        assertEquals(BasicEnum.STATE_A, this.machine.currentState().basic());
    }

    @Test
    void independentTransitionChoosesLargestStateToTransitionOn() {
        AtomicBoolean test = new AtomicBoolean(true);

        // These are two transitions set up separately, but specifying two states in the second qualifier means that one wins
        // It is important to note that having different transition function causes them to combine in the get nextStage
        this.machine.state(MultiStateEnum.A, BasicEnum.START, InnerEnum.STAR).to(MultiStateEnum.B).transitionAlways();
        this.machine.state(MultiStateEnum.A, BasicEnum.START).to(MultiStateEnum.C).transitionWhen(test::get);

        this.machine.poll();

        // The one with more specifiers should have won
        assertEquals(MultiStateEnum.B, this.machine.currentState().multiState());
        assertEquals(BasicEnum.START, this.machine.currentState().basic());
        assertEquals(InnerEnum.STAR, this.machine.currentState().inner());
    }

    /**
     * This test was added because we realized the "state" or "to" methods were not created for this particular
     * permutation of our record components.
     */
    @Test
    void verifyAllRecordsGetCreated() {
        this.machine.state(MultiStateEnum.A, InnerEnum.STAR).to(MultiStateEnum.B, InnerEnum.CIRCLE).transitionAlways();

        this.machine.poll();

        assertEquals(MultiStateEnum.B, this.machine.currentState().multiState());
        assertEquals(BasicEnum.START, this.machine.currentState().basic());
        assertEquals(InnerEnum.CIRCLE, this.machine.currentState().inner());
    }

    @Test
    void multiplePossibleTransitionsShouldChooseTheClosestTime() {
        this.machine.state(BasicEnum.START).to(BasicEnum.STATE_A).transitionAfter(5);
        this.machine.state(InnerEnum.STAR).to(InnerEnum.CIRCLE).transitionAfter(3);

        // Let's move forward 2 seconds to make sure nothing has happened
        SimHooks.stepTiming(2);
        this.machine.poll();

        assertEquals(BasicEnum.START, this.machine.currentState().basic());
        assertEquals(InnerEnum.STAR, this.machine.currentState().inner());

        // One more second should transition STAR -> CIRCLE
        SimHooks.stepTiming(1);
        this.machine.poll();

        assertEquals(BasicEnum.START, this.machine.currentState().basic());
        assertEquals(InnerEnum.CIRCLE, this.machine.currentState().inner());

        // Great, and our original timer is still valid, so after 2 more seconds we should see it transition too
        SimHooks.stepTiming(2);
        this.machine.poll();

        assertEquals(BasicEnum.STATE_A, this.machine.currentState().basic());
        assertEquals(InnerEnum.CIRCLE, this.machine.currentState().inner());
    }

    @Test
    void sameTimeWithDifferentTransitionsChoosesTheLargestFromState() {
        // These are two transitions set up separately, but specifying two states in the second qualifier means that one wins
        this.machine.state(MultiStateEnum.A).to(MultiStateEnum.B).transitionAfter(5);
        // Specify MultiStateEnum in the output so these two transitions aren't compatible
        this.machine.state(MultiStateEnum.A, BasicEnum.START).to(MultiStateEnum.C, BasicEnum.STATE_A).transitionAfter(5);

        // Start by making sure nothing moved
        this.machine.poll();
        assertEquals(MultiStateEnum.A, this.machine.currentState().multiState());
        assertEquals(BasicEnum.START, this.machine.currentState().basic());

        // Move 5 seconds forward and make sure we transitioned the correct state
        SimHooks.stepTiming(5);
        this.machine.poll();

        assertEquals(MultiStateEnum.C, this.machine.currentState().multiState());
        assertEquals(BasicEnum.STATE_A, this.machine.currentState().basic());
    }

    @ParameterizedTest
    @MethodSource("runnableTransitions")
    public void transitionCommandsAreInCorrectOrder(BiConsumer<BasicRecordStateMachine, List<String>> setup) {
        List<String> log = new ArrayList<>();
        setup.accept(machine, log);

        machine.poll();
        Actions.poll();

        // updating the state from an action should run it immediately, meaning we should see its side effect with only
        // the one state machine poll
        assertEquals(List.of("A -> B: B", "B -> C"), log);
        assertEquals(MultiStateEnum.C, machine.currentState().multiState());
    }

    /**
     * There's 24 ways to order our 4 required functions for state machine setup. To ensure that our tests can't
     * possibly fail by only testing one version that happens to work, we test all setup orderings. During testing, it
     * was found that the ordering can make a difference on the output, so this is not just guarding for the sake of it.
     */
    private static Stream<BiConsumer<BasicRecordStateMachine, List<String>>> runnableTransitions() {
        BiConsumer<BasicRecordStateMachine, List<String>> a = (machine, _) -> machine.state(MultiStateEnum.A).to(MultiStateEnum.B).transitionAlways();
        BiConsumer<BasicRecordStateMachine, List<String>> b = (machine, _) -> machine.state(MultiStateEnum.A).to(MultiStateEnum.B).run(Actions.runOnce(() -> machine.transitionTo(MultiStateEnum.C)));
        BiConsumer<BasicRecordStateMachine, List<String>> c = (machine, log) ->  machine.state(MultiStateEnum.A).to(MultiStateEnum.B).run(Actions.runOnce(() -> {
            switch (machine.currentState().multiState()) {
                case A -> log.add("A -> B: A");
                case B -> log.add("A -> B: B");
                case C -> log.add("A -> B: C");
                default -> throw new RuntimeException("Unknown state");
            }
        }));
        BiConsumer<BasicRecordStateMachine, List<String>> d = (machine, log) -> machine.state(MultiStateEnum.B).to(MultiStateEnum.C).run(Actions.runOnce(() -> log.add("B -> C")));

        return Stream.of(
                List.of(a,b,c,d), List.of(a,b,d,c), List.of(a,c,b,d), List.of(a,c,d,b), List.of(a,d,b,c),
                List.of(a,d,c,b), List.of(b,a,c,d), List.of(b,a,d,c), List.of(b,c,a,d), List.of(b,c,d,a),
                List.of(b,d,a,c), List.of(b,d,c,a), List.of(c,a,b,d), List.of(c,a,d,b), List.of(c,b,a,d),
                List.of(c,b,d,a), List.of(c,d,a,b), List.of(c,d,b,a), List.of(d,a,b,c), List.of(d,a,c,b),
                List.of(d,b,a,c), List.of(d,b,c,a), List.of(d,c,a,b), List.of(d,c,b,a)
                )
                .map(consumers -> (
                        (basicRecordStateMachine, strings) ->
                                consumers.forEach(function -> function.accept(basicRecordStateMachine, strings)))
                );
    }

    @Test
    public void willGetAmbiguousTransitionSetupOnSameWhenCallWithSameState() {
        BooleanSupplier transitionLambda = () -> true;

        // These two are valid together because the resulting states wouldn't conflict
        machine.state(BasicEnum.STATE_A).to(BasicEnum.STATE_B).transitionWhen(transitionLambda);
        machine.state(BasicEnum.STATE_A).to(MultiStateEnum.B).transitionWhen(transitionLambda);

        // This conflicts with an already set up transition for the same type of `to` state.
        assertThrows(
                AmbiguousTransitionSetup.class,
                () -> machine.state(BasicEnum.STATE_A).to(BasicEnum.STATE_C).transitionWhen(transitionLambda)
        );
    }

    @Test
    public void willGetAmbiguousTransitionSetupOnSameAlwaysCallWithSameState() {
        // These two are valid together because the resulting states wouldn't conflict
        machine.state(BasicEnum.STATE_A).to(BasicEnum.STATE_B).transitionAlways();
        machine.state(BasicEnum.STATE_A).to(MultiStateEnum.B).transitionAlways();

        // This conflicts with an already set up transition for the same type of `to` state.
        assertThrows(
                AmbiguousTransitionSetup.class,
                () -> machine.state(BasicEnum.STATE_A).to(BasicEnum.STATE_C).transitionAlways()
        );
    }

    @Test
    @Timeout(value = 1, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
    public void infiniteLoop() {
        // So we can start our infinite loop
        machine.state(BasicEnum.START).to(BasicEnum.STATE_A).transitionAlways();

        // Now set up the loop
        machine.state(BasicEnum.START).to(BasicEnum.STATE_A)
                .run(Actions.runOnce(() -> machine.transitionTo(BasicEnum.START)));
        machine.state(BasicEnum.STATE_A).to(BasicEnum.START)
                .run(Actions.runOnce(() -> machine.transitionTo(BasicEnum.STATE_A)));

        assertThrows(
                InfiniteLoop.class,
                () -> machine.poll()
        );
    }
}
