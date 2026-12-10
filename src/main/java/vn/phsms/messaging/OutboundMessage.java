package vn.phsms.messaging;

import java.util.Map;

/** A templated message for one destination. Parameters never carry clinical data (NFR-PRV-06). */
public record OutboundMessage(Channel channel, String destination, String template, Map<String, String> params) {

    public enum Channel { SMS, EMAIL }

    public OutboundMessage {
        params = Map.copyOf(params);
    }
}
