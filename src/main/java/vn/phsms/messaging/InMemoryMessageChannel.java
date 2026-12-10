package vn.phsms.messaging;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Optional;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Non-production channel (SDS 11 DA-05: no SMS free tier; email provider is OD-07). Keeps the last
 * messages in memory and never logs their content. Enabled by {@code phsms.messaging.channel=in-memory}.
 */
@Component
@ConditionalOnProperty(name = "phsms.messaging.channel", havingValue = "in-memory")
public class InMemoryMessageChannel implements MessageChannelPort {

    private static final int CAPACITY = 1_000;
    private final Deque<OutboundMessage> sent = new ArrayDeque<>();

    InMemoryMessageChannel() {
        org.slf4j.LoggerFactory.getLogger(InMemoryMessageChannel.class)
                .warn("In-memory message channel active: no SMS or email leaves this process (OD-07)");
    }

    @Override
    public synchronized void send(OutboundMessage message) {
        if (sent.size() == CAPACITY) {
            sent.removeFirst();
        }
        sent.addLast(message);
    }

    /** Most recent message sent to {@code destination}. */
    public synchronized Optional<OutboundMessage> lastSentTo(String destination) {
        var it = sent.descendingIterator();
        while (it.hasNext()) {
            OutboundMessage m = it.next();
            if (m.destination().equals(destination)) {
                return Optional.of(m);
            }
        }
        return Optional.empty();
    }

    public synchronized long countSentTo(String destination) {
        return sent.stream().filter(m -> m.destination().equals(destination)).count();
    }
}
