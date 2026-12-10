package vn.phsms.messaging;

/**
 * Outbound email/SMS/Zalo delivery (SDS 02 §3, EXT-02..04). Implementations never run inside a
 * business transaction (SDS 07 §2): callers send after commit.
 */
public interface MessageChannelPort {

    void send(OutboundMessage message);
}
