package games.brennan.dungeontotems.curse;

/**
 * When an Insomnia phantom strikes, pure so it unit-tests without a level ({@link InsomniaHunt} runs it each tick).
 *
 * <p>The phantom hunts one entity, its quarry: the one whose curse called it. While the quarry is under cover
 * ({@code DungeonTotemsApi#shelteredFromPhantoms}: a roof, or a carriage on Dungeon Train) it waits overhead and
 * any swoop at the quarry is called off, since it would only hit the roof. Once the quarry has stood in the open
 * for {@link #STRIKE_GRACE_TICKS}, it strikes; after each swoop it circles for a cooldown, vanilla's 8 to 12 seconds,
 * before the next. A phantom that has picked some other target is left to vanilla.</p>
 */
public final class InsomniaHuntRules {

    /** Ticks in the open before a waiting phantom strikes: a quick dash across a gap is a gamble, lingering is not. */
    public static final int STRIKE_GRACE_TICKS = 20;
    /** Circling after a swoop before the next, as vanilla's 8 to 12 seconds between swoops. */
    public static final int COOLDOWN_MIN_TICKS = 160;
    public static final int COOLDOWN_SPREAD_TICKS = 80;

    public enum Action {
        /** Leave the phantom's target alone. */
        NONE,
        /** Drop the target: the quarry took cover, so a swoop would hit the roof. */
        CALL_OFF,
        /** Target the quarry: vanilla's attack goal swoops half a second later. */
        STRIKE
    }

    /**
     * What a phantom remembers between ticks.
     *
     * @param exposedTicks ticks the quarry has been in the open, capped at the grace
     * @param cooldown     ticks left before it may strike again
     * @param hadTarget    whether it had a target last tick, to see a swoop end
     */
    public record State(int exposedTicks, int cooldown, boolean hadTarget) {
        public static final State START = new State(0, 0, false);
    }

    public record Step(State next, Action action) {}

    private InsomniaHuntRules() {}

    /**
     * One tick.
     *
     * @param sheltered      the quarry is under cover
     * @param targetsQuarry  the phantom's target is its quarry
     * @param targetsOther   the phantom targets someone else
     * @param freshCooldown  the cooldown to start if a swoop just ended (the caller rolls it)
     */
    public static Step step(State state, boolean sheltered, boolean targetsQuarry, boolean targetsOther, int freshCooldown) {
        boolean hasTarget = targetsQuarry || targetsOther;
        int cooldown = Math.max(0, state.cooldown() - 1);
        if (state.hadTarget() && !hasTarget) cooldown = Math.max(cooldown, freshCooldown);

        if (targetsOther) return new Step(new State(0, cooldown, true), Action.NONE);
        if (sheltered) {
            // Calling a swoop off is not the end of one, so it starts no cooldown.
            return new Step(new State(0, cooldown, false), targetsQuarry ? Action.CALL_OFF : Action.NONE);
        }
        int exposed = Math.min(STRIKE_GRACE_TICKS, state.exposedTicks() + 1);
        if (!hasTarget && exposed >= STRIKE_GRACE_TICKS && cooldown == 0) {
            return new Step(new State(exposed, 0, true), Action.STRIKE);
        }
        return new Step(new State(exposed, cooldown, hasTarget), Action.NONE);
    }
}
