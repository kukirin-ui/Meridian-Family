package app.meridian.core.state;

import app.meridian.core.update.ReleasePolicy;

import com.meridian.core.elevation.LinkTokens;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/** JVM checks for the connection machine and release hash rules. Run with javac + java. */
public final class LinkMachineTest {
    public static void main(String[] args) throws Exception {
        neverPairedStartOpensSetup();
        pairedStartReconnects();
        connectedStartIsIgnored();
        inProgressStartIsIgnored();
        connectedElevation();
        localHelperKeepsDetail();
        helperStoppedAsksReconnect();
        dropReturnsDisconnectedWithoutSetup();
        wirelessOffIsDisconnected();
        droppedLinkStaysDisconnected();
        otherFailureIsError();
        connectingWhilePairedIsReconnecting();
        connectingWhileNewIsConnecting();
        unsupportedIsError();
        pairedDetailAdvancesToConnecting();
        forgottenClearsPairing();
        sha256RoundTrip();
        versionCompare();
        System.out.println("LinkMachineTest OK");
    }

    private static void neverPairedStartOpensSetup() {
        LinkSnapshot s = LinkMachine.initial(false);
        LinkMachine.Decision d = LinkMachine.onStart(s);
        eq(d.action, LinkMachine.Action.OPEN_SETUP);
        eq(d.snapshot.phase, LinkSnapshot.Phase.DISCONNECTED);
    }

    private static void pairedStartReconnects() {
        LinkSnapshot s = LinkMachine.initial(true);
        LinkMachine.Decision d = LinkMachine.onStart(s);
        eq(d.action, LinkMachine.Action.RECONNECT);
        eq(d.snapshot.phase, LinkSnapshot.Phase.RECONNECTING);
        eq(true, d.snapshot.everPaired);
    }

    private static void connectedStartIsIgnored() {
        LinkSnapshot s = new LinkSnapshot(LinkSnapshot.Phase.CONNECTED, "127.0.0.1:5555", null, true, true);
        LinkMachine.Decision d = LinkMachine.onStart(s);
        eq(d.action, LinkMachine.Action.IGNORE);
        eq(d.snapshot.phase, LinkSnapshot.Phase.CONNECTED);
    }

    private static void inProgressStartIsIgnored() {
        LinkSnapshot s = LinkMachine.onProbeStarted(LinkMachine.initial(true));
        eq(LinkMachine.onStart(s).action, LinkMachine.Action.IGNORE);
    }

    private static void connectedElevation() {
        LinkSnapshot s = LinkMachine.onElevation(LinkMachine.initial(true), 2, "helper running", "192.168.1.8:42123");
        eq(s.phase, LinkSnapshot.Phase.CONNECTED);
        eq(s.endpoint, "192.168.1.8:42123");
        eq(null, s.detail);
        eq(true, s.everPaired);
        eq(true, s.wasLive);
    }

    private static void localHelperKeepsDetail() {
        LinkSnapshot s = LinkMachine.onElevation(
                LinkMachine.initial(true), 2, LinkTokens.LOCAL_HELPER, "192.168.1.8:42123");
        eq(s.phase, LinkSnapshot.Phase.CONNECTED);
        eq(LinkTokens.LOCAL_HELPER, s.detail);
    }

    private static void helperStoppedAsksReconnect() {
        LinkSnapshot live = new LinkSnapshot(
                LinkSnapshot.Phase.CONNECTED, "10.0.0.2:1", LinkTokens.LOCAL_HELPER, true, true);
        LinkSnapshot s = LinkMachine.onElevation(live, 0, LinkTokens.HELPER_STOPPED, "10.0.0.2:1");
        eq(s.phase, LinkSnapshot.Phase.DISCONNECTED);
        eq(LinkTokens.HELPER_STOPPED, s.detail);
        eq(LinkMachine.onStart(s).action, LinkMachine.Action.RECONNECT);
    }

    private static void dropReturnsDisconnectedWithoutSetup() {
        LinkSnapshot live = new LinkSnapshot(LinkSnapshot.Phase.CONNECTED, "192.168.1.8:42123", null, true, true);
        LinkSnapshot dropped = LinkMachine.onElevation(live, 0, "connection dropped", null);
        eq(dropped.phase, LinkSnapshot.Phase.DISCONNECTED);
        eq(true, dropped.everPaired);
        eq(LinkMachine.onStart(dropped).action, LinkMachine.Action.RECONNECT);
    }

    private static void wirelessOffIsDisconnected() {
        LinkSnapshot s = LinkMachine.onElevation(
                LinkMachine.onProbeStarted(LinkMachine.initial(true)),
                0,
                "reconnect failed: timeout — turn Wireless debugging ON, then tap Reconnect",
                null);
        eq(s.phase, LinkSnapshot.Phase.DISCONNECTED);
        eq(true, s.everPaired);
    }

    private static void droppedLinkStaysDisconnected() {
        LinkSnapshot s = LinkMachine.onElevation(
                LinkMachine.onProbeStarted(LinkMachine.initial(true)),
                0,
                "reconnect failed: Stream closed. — leave Wireless debugging on, then tap Reconnect",
                "127.0.0.1:37123");
        eq(s.phase, LinkSnapshot.Phase.DISCONNECTED);
        eq(true, s.everPaired);
        eq(LinkMachine.onStart(s).action, LinkMachine.Action.RECONNECT);
    }

    private static void otherFailureIsError() {
        LinkSnapshot s = LinkMachine.onElevation(
                LinkMachine.onProbeStarted(LinkMachine.initial(true)),
                0,
                "reconnect failed: key rejected",
                "127.0.0.1:1");
        eq(s.phase, LinkSnapshot.Phase.ERROR);
        eq(LinkMachine.onStart(s).action, LinkMachine.Action.RECONNECT);
    }

    private static void connectingWhilePairedIsReconnecting() {
        LinkSnapshot s = LinkMachine.onElevation(LinkMachine.initial(true), 0, "connecting…", null);
        eq(s.phase, LinkSnapshot.Phase.RECONNECTING);
    }

    private static void connectingWhileNewIsConnecting() {
        LinkSnapshot s = LinkMachine.onElevation(LinkMachine.initial(false), -1, "connecting…", null);
        eq(s.phase, LinkSnapshot.Phase.CONNECTING);
    }

    private static void unsupportedIsError() {
        LinkSnapshot s = LinkMachine.onElevation(LinkMachine.initial(false), -2, "needs Android 11+", null);
        eq(s.phase, LinkSnapshot.Phase.ERROR);
    }

    private static void pairedDetailAdvancesToConnecting() {
        LinkSnapshot pairing = LinkMachine.onPairStarted(LinkMachine.initial(false));
        LinkSnapshot s = LinkMachine.onElevation(pairing, 0, "paired", null);
        eq(s.phase, LinkSnapshot.Phase.CONNECTING);
        eq(true, s.everPaired);
    }

    private static void forgottenClearsPairing() {
        LinkSnapshot live = new LinkSnapshot(LinkSnapshot.Phase.CONNECTED, "10.0.0.2:1", null, true, true);
        LinkSnapshot s = LinkMachine.onElevation(live, -1, "forgotten", null);
        eq(s.phase, LinkSnapshot.Phase.DISCONNECTED);
        eq(false, s.everPaired);
        eq(null, s.endpoint);
        eq(LinkMachine.onStart(s).action, LinkMachine.Action.OPEN_SETUP);
    }

    private static void sha256RoundTrip() throws Exception {
        byte[] data = "meridian".getBytes(StandardCharsets.UTF_8);
        String hex = ReleasePolicy.sha256Hex(data);
        eq(true, ReleasePolicy.sha256Matches(data, hex.toUpperCase()));
        eq(false, ReleasePolicy.sha256Matches(data, "ab"));
        File tmp = Files.createTempFile("meridian-hash", ".bin").toFile();
        Files.write(tmp.toPath(), data);
        eq(true, ReleasePolicy.sha256FileMatches(tmp, hex));
        tmp.delete();
    }

    private static void versionCompare() {
        eq(true, ReleasePolicy.isNewer(5, 4));
        eq(false, ReleasePolicy.isNewer(4, 4));
        eq(false, ReleasePolicy.isNewer(3, 4));
    }

    private static void eq(Object actual, Object expected) {
        if (actual == null ? expected != null : !actual.equals(expected)) {
            throw new AssertionError("expected " + expected + " but was " + actual);
        }
    }
}
