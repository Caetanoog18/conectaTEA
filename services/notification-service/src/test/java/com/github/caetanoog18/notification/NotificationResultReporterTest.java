package com.github.caetanoog18.notification;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.Mockito.*;

class NotificationResultReporterTest {
    @Test
    void shouldConfirmSuccessfulReport() throws Exception {
        NotificationInbox inbox = mock(NotificationInbox.class);
        InvitationApiClient api = mock(InvitationApiClient.class);

        var result = new NotificationInbox.Result(
                UUID.randomUUID(),
                "SENT",
                1,
                null
        );

        when(inbox.claimResult()).thenReturn(Optional.of(result)).thenReturn(Optional.empty());

        new NotificationResultReporter(inbox, api).report();

        verify(api).report(result);
        verify(inbox).reported(result.eventId());
    }

    @Test
    void shouldKeepUnconfirmedResultOnFailure() throws Exception {
        NotificationInbox inbox = mock(NotificationInbox.class);
        InvitationApiClient api = mock(InvitationApiClient.class);

        var result = new NotificationInbox.Result(
                UUID.randomUUID(),
                "SENT",
                1,
                null
        );

        when(inbox.claimResult()).thenReturn(Optional.of(result));

        doThrow(new IOException()).when(api).report(result);

        new NotificationResultReporter(inbox, api).report();

        verify(inbox, never()).reported(any());
    }
}