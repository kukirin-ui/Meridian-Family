// SPDX-License-Identifier: Apache-2.0
package com.meridian.core.elevation.server;

import com.meridian.core.elevation.BinderState;

import java.util.Arrays;
import java.util.List;

/** JVM checks for the shell priority plan and the binder state Gaming reads. */
public final class AppPriorityTest {
    public static void main(String[] args) {
        packages();
        highUsesArgv();
        normalUndoes();
        combineKeepsRealLines();
        binderState();
        System.out.println("AppPriorityTest OK");
    }

    private static void packages() {
        eq(true, AppPriority.validPackage("com.meridian.shell.gaming"));
        eq(true, AppPriority.validPackage("com.meridian.core"));
        eq(false, AppPriority.validPackage("com.meridian.shell.gaming;id"));
        eq(false, AppPriority.validPackage("../etc"));
        eq(false, AppPriority.validPackage("-com.foo"));
        eq(false, AppPriority.validPackage("gaming"));
        eq(false, AppPriority.validPackage(null));
        eq(null, AppPriority.parse("root"));
        eq(AppPriority.Level.HIGH, AppPriority.parse("high"));
        eq(AppPriority.Level.NORMAL, AppPriority.parse("normal"));
    }

    private static void highUsesArgv() {
        List<AppPriority.Step> steps = AppPriority.steps("com.meridian.shell.gaming", AppPriority.Level.HIGH);
        eq(true, steps.size() >= 4);
        boolean standby = false;
        boolean whitelist = false;
        boolean game = false;
        for (AppPriority.Step step : steps) {
            String joined = String.join(" ", step.argv);
            if (joined.contains("sh -c") || joined.contains(";")) {
                throw new AssertionError("shell string in " + joined);
            }
            if (Arrays.asList(step.argv).contains("com.meridian.shell.gaming")
                    && joined.startsWith("am set-standby-bucket")
                    && joined.endsWith("active")) {
                standby = true;
            }
            if (joined.equals("cmd deviceidle whitelist +com.meridian.shell.gaming")) whitelist = true;
            if (joined.equals("cmd game mode performance com.meridian.shell.gaming")) game = true;
        }
        eq(true, standby);
        eq(true, whitelist);
        eq(true, game);
    }

    private static void normalUndoes() {
        List<AppPriority.Step> steps = AppPriority.steps("com.meridian.chat", AppPriority.Level.NORMAL);
        boolean removed = false;
        boolean bucket = false;
        for (AppPriority.Step step : steps) {
            String joined = String.join(" ", step.argv);
            if (joined.equals("cmd deviceidle whitelist -com.meridian.chat")) removed = true;
            if (joined.equals("am set-standby-bucket com.meridian.chat working_set")) bucket = true;
        }
        eq(true, removed);
        eq(true, bucket);
    }

    private static void combineKeepsRealLines() {
        AppPriority.Report report = AppPriority.combine(Arrays.asList(
                new AppPriority.Outcome("standby active", 0, "", ""),
                new AppPriority.Outcome("game mode performance", 255, "", "Unknown command")));
        eq(0, report.exit);
        eq(true, report.stdout.contains("1 of 2 accepted"));
        eq(true, report.stdout.contains("Unknown command"));
        eq(true, report.stdout.contains("exit 255"));
        AppPriority.Report none = AppPriority.combine(Arrays.asList(
                new AppPriority.Outcome("doze whitelist", 1, "", "denied")));
        eq(1, none.exit);
        eq(true, none.stdout.contains("0 of 1 accepted"));
        eq(true, none.stdout.contains("denied"));
    }

    private static void binderState() {
        eq(1, BinderState.forClient(2));
        eq(0, BinderState.forClient(1));
        eq(-1, BinderState.forClient(0));
        eq(-1, BinderState.forClient(-1));
    }

    private static void eq(Object actual, Object expected) {
        if (actual == null ? expected != null : !actual.equals(expected)) {
            throw new AssertionError("expected " + expected + " but was " + actual);
        }
    }
}
