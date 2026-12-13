package games.brennan.dungeontotems;

import games.brennan.dungeontotems.curse.InsomniaHuntRules;
import games.brennan.dungeontotems.curse.InsomniaHuntRules.Action;
import games.brennan.dungeontotems.curse.InsomniaHuntRules.State;
import games.brennan.dungeontotems.curse.InsomniaHuntRules.Step;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InsomniaHuntRulesTest {

    private static final int COOLDOWN = 200;

    /** Runs {@code ticks} ticks with the target as the rules leave it, and returns the tick it struck on (or -1). */
    private static int ticksToStrike(State start, boolean sheltered, int ticks) {
        State state = start;
        for (int t = 1; t <= ticks; t++) {
            Step step = InsomniaHuntRules.step(state, sheltered, false, false, COOLDOWN);
            if (step.action() == Action.STRIKE) return t;
            state = step.next();
        }
        return -1;
    }

    @Test
    void neverStrikesWhileTheQuarryIsUnderCover() {
        assertEquals(-1, ticksToStrike(State.START, true, 10_000));
    }

    @Test
    void strikesAfterTheGraceInTheOpen() {
        assertEquals(InsomniaHuntRules.STRIKE_GRACE_TICKS, ticksToStrike(State.START, false, 1_000));
    }

    @Test
    void takingCoverRestartsTheGrace() {
        State state = State.START;
        for (int t = 0; t < InsomniaHuntRules.STRIKE_GRACE_TICKS - 1; t++) {
            state = InsomniaHuntRules.step(state, false, false, false, COOLDOWN).next();
        }
        state = InsomniaHuntRules.step(state, true, false, false, COOLDOWN).next();
        assertEquals(0, state.exposedTicks());
        assertEquals(InsomniaHuntRules.STRIKE_GRACE_TICKS, ticksToStrike(state, false, 1_000));
    }

    @Test
    void callsOffASwoopWhenTheQuarryTakesCover() {
        Step step = InsomniaHuntRules.step(new State(20, 0, true), true, true, false, COOLDOWN);
        assertEquals(Action.CALL_OFF, step.action());
        assertFalse(step.next().hadTarget(), "calling off is not a finished swoop");
        assertEquals(0, step.next().cooldown());
    }

    @Test
    void aFinishedSwoopCoolsDownBeforeTheNext() {
        // Last tick it had the quarry as target; now the swoop has ended (vanilla dropped the target).
        Step ended = InsomniaHuntRules.step(new State(20, 0, true), false, false, false, COOLDOWN);
        assertEquals(Action.NONE, ended.action());
        assertEquals(COOLDOWN, ended.next().cooldown());
        int strikeAt = ticksToStrike(ended.next(), false, 1_000);
        assertEquals(COOLDOWN, strikeAt, "strikes again once the cooldown has run out");
    }

    @Test
    void leavesAPhantomTargetingSomeoneElseAlone() {
        Step step = InsomniaHuntRules.step(new State(20, 0, false), true, false, true, COOLDOWN);
        assertEquals(Action.NONE, step.action());
        Step open = InsomniaHuntRules.step(new State(20, 0, false), false, false, true, COOLDOWN);
        assertEquals(Action.NONE, open.action());
    }

    @Test
    void holdsWhileItAlreadyTargetsTheQuarryInTheOpen() {
        Step step = InsomniaHuntRules.step(new State(20, 0, true), false, true, false, COOLDOWN);
        assertEquals(Action.NONE, step.action());
        assertTrue(step.next().hadTarget());
    }
}
