package app.msime.android;

/** 删除键一次按压的仲裁：普通退格等松手，左滑只取消按下时的待提交内容。 */
public final class BackspaceGesturePolicy {
    public static final float LEFT_DISTANCE_DP = 32f;
    public static final float DIRECTION_RATIO = 1.5f;
    public enum Phase { PRESS, LEFT, UP, REPEAT, DONE, CANCELLED }
    public enum Action { NONE, DELETE, CLEAR_PENDING }

    private Phase phase = Phase.CANCELLED;
    private boolean pendingAtDown;

    public void begin(boolean pending) {
        pendingAtDown = pending;
        phase = Phase.PRESS;
    }

    public Phase phase() { return phase; }

    public boolean left(float dx, float dy, float density) {
        if (phase == Phase.LEFT) return true;
        if (phase != Phase.PRESS && phase != Phase.REPEAT) return false;
        if (dx > -LEFT_DISTANCE_DP * density || -dx < Math.abs(dy) * DIRECTION_RATIO) return false;
        phase = phase == Phase.REPEAT ? Phase.CANCELLED : Phase.LEFT;
        return true;
    }

    public boolean allowsUp(float dx, float dy) {
        return phase == Phase.UP || ((phase == Phase.PRESS || phase == Phase.REPEAT)
            && dy < 0 && -dy >= Math.abs(dx) * DIRECTION_RATIO);
    }

    public void up() { phase = Phase.UP; }

    public Action hold() {
        if (phase != Phase.PRESS && phase != Phase.REPEAT) return Action.NONE;
        if (pendingAtDown) {
            phase = Phase.DONE;
            return Action.CLEAR_PENDING;
        }
        phase = Phase.REPEAT;
        return Action.DELETE;
    }

    public Action release() {
        if (phase == Phase.PRESS) return Action.DELETE;
        if (phase == Phase.LEFT && pendingAtDown) return Action.CLEAR_PENDING;
        return Action.NONE;
    }

    public void cancel() { phase = Phase.CANCELLED; }
}
