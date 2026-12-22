package vn.phsms.support.fakes;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.phsms.notifications.push.PushFailedException;
import vn.phsms.notifications.push.PushMessage;
import vn.phsms.notifications.push.PushSender;

/**
 * The push sender fake: it records the notifications sent to each push token instead of sending them. A job also
 * notifies the Customers of other tests, so everything here is asked and set for one push token. It refuses to send
 * while a transaction is open, because the real one may take long and would keep a database connection.
 */
public final class FakePushSender implements PushSender {

    private final Map<String, List<PushMessage>> sent = new ConcurrentHashMap<>();
    private final Map<String, AtomicInteger> attempts = new ConcurrentHashMap<>();
    private final Map<String, Runnable> onArrival = new ConcurrentHashMap<>();
    private final Set<String> failing = ConcurrentHashMap.newKeySet();
    private final Set<String> uninstalled = ConcurrentHashMap.newKeySet();

    /** The notifications sent to the device with this push token, in order. */
    public List<PushMessage> sentTo(String pushToken) {
        return List.copyOf(sent.getOrDefault(pushToken, List.of()));
    }

    /** How many times a notification was sent to the device with this push token, whether it arrived or not. */
    public int attemptsFor(String pushToken) {
        return attempts.getOrDefault(pushToken, new AtomicInteger()).get();
    }

    /** Runs this when a notification reaches the device with this push token, before it counts as sent. */
    public void onArrival(String pushToken, Runnable action) {
        onArrival.put(pushToken, action);
    }

    /** Fails to send to this push token until {@link #recover}, as while Firebase is unavailable. */
    public void fail(String pushToken) {
        failing.add(pushToken);
    }

    public void recover(String pushToken) {
        failing.remove(pushToken);
    }

    /** Makes this push token reach no device any more, as after the app was uninstalled. */
    public void uninstallApp(String pushToken) {
        uninstalled.add(pushToken);
    }

    @Override
    public boolean send(String pushToken, PushMessage message) {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("A notification is sent while a database transaction is open");
        }
        attempts.computeIfAbsent(pushToken, _ -> new AtomicInteger()).incrementAndGet();
        if (failing.contains(pushToken)) {
            throw new PushFailedException("Firebase is unavailable", new IllegalStateException("Set by the test"));
        }
        if (uninstalled.contains(pushToken)) {
            return false;
        }
        onArrival.getOrDefault(pushToken, () -> {}).run();
        sent.computeIfAbsent(pushToken, _ -> new CopyOnWriteArrayList<>()).add(message);
        return true;
    }

    public void reset() {
        sent.clear();
        attempts.clear();
        onArrival.clear();
        failing.clear();
        uninstalled.clear();
    }
}
