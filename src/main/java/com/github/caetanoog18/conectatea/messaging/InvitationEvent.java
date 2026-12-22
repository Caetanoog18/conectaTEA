package com.github.caetanoog18.conectatea.messaging;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public record InvitationEvent(UUID eventId) {
    private static final Pattern FORMAT = Pattern.compile(
            "\\{\"eventId\":\"([0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12})\",\"version\":1}"
    );

    public InvitationEvent {
        if (eventId == null) {
            throw new IllegalArgumentException("Missing event identifier");
        }
    }

    public byte[] serialize() {
        String json = "{\"eventId\":\"" + eventId + "\",\"version\":1}";
        return json.getBytes(StandardCharsets.UTF_8);
    }

    public static InvitationEvent deserialize(byte[] body) {
        if (body == null || body.length > 128) {
            throw new IllegalArgumentException("Invalid event size");
        }

        String json = new String(body, StandardCharsets.UTF_8);
        Matcher matcher = FORMAT.matcher(json);

        if (!matcher.matches()) {
            throw new IllegalArgumentException("Invalid invitation event");
        }

        return new InvitationEvent(UUID.fromString(matcher.group(1)));
    }
}