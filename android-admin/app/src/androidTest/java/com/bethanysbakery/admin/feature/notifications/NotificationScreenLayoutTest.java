package com.bethanysbakery.admin.feature.notifications;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.TextView;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.bethanysbakery.admin.R;

import org.junit.Test;
import org.junit.runner.RunWith;

/** A7 notification screens must expose filters, retry, warnings, and masked-read-only regions. */
@RunWith(AndroidJUnit4.class)
public class NotificationScreenLayoutTest {

    @Test
    public void queueScreenExposesFiltersRefreshAndRetryRegions() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
            View queue = LayoutInflater.from(context)
                    .inflate(R.layout.activity_notification_queue, null, false);

            assertNotNull(queue.findViewById(R.id.notificationQueueTitle));
            assertNotNull(queue.findViewById(R.id.notificationQueueHint));
            assertNotNull(queue.findViewById(R.id.notificationFilterFailed));
            assertNotNull(queue.findViewById(R.id.notificationFilterQueued));
            assertNotNull(queue.findViewById(R.id.notificationFilterSent));
            assertNotNull(queue.findViewById(R.id.notificationFilterSuppressed));
            assertNotNull(queue.findViewById(R.id.notificationQueueRefresh));
            assertNotNull(queue.findViewById(R.id.notificationQueueList));
            assertNotNull(queue.findViewById(R.id.notificationQueueLoadMore));
            assertNotNull(queue.findViewById(R.id.notificationQueueStatus));

            Button loadMore = queue.findViewById(R.id.notificationQueueLoadMore);
            assertEquals(View.GONE, loadMore.getVisibility());
        });
    }

    @Test
    public void settingsTabExposesNotificationsEntry() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
            View settings = LayoutInflater.from(context)
                    .inflate(R.layout.fragment_settings, null, false);
            assertNotNull(settings.findViewById(R.id.settingsNotifications));
            assertNotNull(settings.findViewById(R.id.settingsNotificationsSummary));

            View shell = LayoutInflater.from(context)
                    .inflate(R.layout.activity_bakery_shell, null, false);
            assertNotNull(shell.findViewById(R.id.tabSettings));
        });
    }

    @Test
    public void menuEditorExposesDefaultNotifyAndNoResendHelp() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
            View editor = LayoutInflater.from(context)
                    .inflate(R.layout.activity_menu_editor, null, false);

            assertNotNull(editor.findViewById(R.id.notificationEnabled));
            assertNotNull(editor.findViewById(R.id.notifyAt));
            assertNotNull(editor.findViewById(R.id.notificationDefault));
            assertNotNull(editor.findViewById(R.id.useDefaultNotifyAt));
            assertNotNull(editor.findViewById(R.id.notificationState));
            assertNotNull(editor.findViewById(R.id.noResendHelp));
            assertNotNull(editor.findViewById(R.id.previewRecipientsButton));
            assertNotNull(editor.findViewById(R.id.viewRecipientsButton));
            assertNotNull(editor.findViewById(R.id.cancelMenuButton));
            assertNotNull(editor.findViewById(R.id.cancelDateButton));

            TextView help = editor.findViewById(R.id.noResendHelp);
            assertTrue(help.getText().toString().length() > 0);
        });
    }

    @Test
    public void cancellationDialogRequiresAcknowledgementAndReason() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
            View dialog = LayoutInflater.from(context)
                    .inflate(R.layout.dialog_cancel_confirmation, null, false);

            assertNotNull(dialog.findViewById(R.id.cancelWarning));
            assertNotNull(dialog.findViewById(R.id.cancelRecipients));
            assertNotNull(dialog.findViewById(R.id.cancelRecipientNote));
            assertNotNull(dialog.findViewById(R.id.cancelReason));
            assertNotNull(dialog.findViewById(R.id.cancelAcknowledgement));

            CheckBox acknowledgement = dialog.findViewById(R.id.cancelAcknowledgement);
            assertFalse("acknowledgement must start unchecked", acknowledgement.isChecked());
            TextView warning = dialog.findViewById(R.id.cancelWarning);
            assertTrue("warning must explain consequences",
                    warning.getText().toString().contains("Refunds are manual"));
        });
    }

    @Test
    public void bakeListExposesReminderActionAndStatus() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
            View bakeList = LayoutInflater.from(context)
                    .inflate(R.layout.activity_bake_list, null, false);

            assertNotNull(bakeList.findViewById(R.id.bakeListReminder));
            assertNotNull(bakeList.findViewById(R.id.bakeListReminderStatus));
        });
    }

    @Test
    public void recipientPreviewExposesPagedReadOnlyRegions() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
            View preview = LayoutInflater.from(context)
                    .inflate(R.layout.activity_recipient_preview, null, false);

            assertNotNull(preview.findViewById(R.id.previewTitle));
            assertNotNull(preview.findViewById(R.id.previewCount));
            assertNotNull(preview.findViewById(R.id.previewChannels));
            assertNotNull(preview.findViewById(R.id.previewAsOf));
            assertNotNull(preview.findViewById(R.id.previewNote));
            assertNotNull(preview.findViewById(R.id.recipientList));
            assertNotNull(preview.findViewById(R.id.previewLoadMore));
        });
    }
}
