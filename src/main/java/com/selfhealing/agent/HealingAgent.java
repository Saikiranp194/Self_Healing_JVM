package com.selfhealing.agent;

import com.selfhealing.monitor.HealingMonitor;
import net.bytebuddy.agent.builder.AgentBuilder;
import net.bytebuddy.asm.Advice;
import net.bytebuddy.matcher.ElementMatchers;
import java.lang.instrument.Instrumentation;

public class HealingAgent {

    public static void premain(String agentArgs, Instrumentation instrumentation) {
        String pkg = agentArgs != null && !agentArgs.isEmpty() ? agentArgs : "com.selfhealing.demo";
        install(instrumentation, pkg);
    }

    public static void agentmain(String agentArgs, Instrumentation instrumentation) {
        String pkg = agentArgs != null && !agentArgs.isEmpty() ? agentArgs : "com.selfhealing.demo";
        install(instrumentation, pkg);
    }

    public static void install(Instrumentation instrumentation, String targetPackage) {
        HealingMonitor.getInstance();

        new AgentBuilder.Default()
            .type(ElementMatchers.nameStartsWith(targetPackage))
            .transform((builder, typeDescription, classLoader, module, protectionDomain) ->
                builder.visit(Advice.to(HealingAdvice.class)
                    .on(ElementMatchers.isMethod()
                        .and(ElementMatchers.not(ElementMatchers.isSynthetic()))
                        .and(ElementMatchers.not(ElementMatchers.isConstructor())))))
            .installOn(instrumentation);

        System.out.println("[SelfHeal] Agent installed. Watching: " + targetPackage);
        System.out.println("[SelfHeal] Dashboard -> http://localhost:7070");
    }
}