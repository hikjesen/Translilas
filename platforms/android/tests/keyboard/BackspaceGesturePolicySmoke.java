import app.msime.android.BackspaceGesturePolicy;
import app.msime.android.BackspaceGesturePolicy.Action;
import app.msime.android.BackspaceGesturePolicy.Phase;

/** 验证手势不会在清组词或取消后补做编辑器退格。 */
public final class BackspaceGesturePolicySmoke {
    public static void main(String[] args) {
        BackspaceGesturePolicy gesture = new BackspaceGesturePolicy();
        gesture.begin(true);
        check(!gesture.left(-31, 0, 1), "阈值前仍是点按");
        check(gesture.left(-32, 0, 1), "左滑达到阈值");
        check(!gesture.allowsUp(0, -100), "左滑锁定后不转上滑");
        check(gesture.hold() == Action.NONE && gesture.release() == Action.CLEAR_PENDING, "左滑只清组词");
        gesture.begin(false);
        check(gesture.left(-64, 20, 2) && gesture.release() == Action.NONE, "无组词左滑不删字");
        gesture.begin(true);
        check(!gesture.left(-32, 30, 1), "斜向移动不误认左滑");
        check(gesture.hold() == Action.CLEAR_PENDING, "长按清组词");
        check(gesture.hold() == Action.NONE && gesture.release() == Action.NONE, "清空后不继续连删");
        check(!gesture.allowsUp(0, -100), "长按清空后不再快速删除");
        gesture.begin(false);
        check(gesture.hold() == Action.DELETE && gesture.hold() == Action.DELETE, "无组词可连删");
        check(gesture.left(-40, 0, 1) && gesture.phase() == Phase.CANCELLED, "连删后左移只停止");
        check(gesture.release() == Action.NONE, "连删停止后松手不再删除");
        gesture.begin(true);
        check(gesture.allowsUp(0, -50), "上滑可进入既有判定");
        gesture.up();
        check(!gesture.left(-100, 0, 1) && gesture.release() == Action.NONE, "上滑不叠加组词清空");
        gesture.begin(false);
        check(gesture.release() == Action.DELETE, "短按松手删除一次");
        gesture.cancel();
        check(gesture.release() == Action.NONE && gesture.hold() == Action.NONE, "取消后无延迟动作");
        System.out.println("删除键触摸仲裁通过");
    }

    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
}
