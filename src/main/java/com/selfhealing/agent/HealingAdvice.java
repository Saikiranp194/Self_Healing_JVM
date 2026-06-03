package com.selfhealing.agent;
import com.selfhealing.healer.ExceptionHealer;
import net.bytebuddy.asm.Advice;
public class HealingAdvice {
    @Advice.OnMethodExit(onThrowable = Throwable.class, suppress = Throwable.class)
    public static void onException(
            @Advice.Origin String origin,
            @Advice.Thrown(readOnly = false) Throwable thrown
    ) {
        if (thrown == null) return;
        try {
            String context = origin.replace('#', '.').split("\\^(")[0];
            int lastDot = context.lastIndexOf('.');
            if (lastDot > 0) {
                String full = context.substring(0, lastDot);
                String mName = context.substring(lastDot + 1);
                int classLastDot = full.lastIndexOf('.');
                String cName = classLastDot >= 0 ? full.substring(classLastDot + 1) : full;
                context = cName + "." + mName;
            }
            ExceptionHealer.heal(thrown, context, null);
            thrown = null;
        } catch (Exception e) {
            System.err.println("[SelfHeal] Healer failed: " + e.getMessage());
        }
    }
}
