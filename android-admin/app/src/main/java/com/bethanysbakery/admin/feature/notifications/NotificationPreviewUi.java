package com.bethanysbakery.admin.feature.notifications;

import android.content.Context;
import android.content.Intent;

import androidx.appcompat.app.AlertDialog;

import com.bethanysbakery.admin.R;
import com.bethanysbakery.admin.feature.menus.MenuDateUtils;
import com.bethanysbakery.admin.feature.menus.NotificationRecipientPreview;
import com.bethanysbakery.admin.feature.menus.RecipientChannelCounts;

/** Shared recipient-preview launch and confirmation dialog for admin notification actions. */
public final class NotificationPreviewUi {
    private NotificationPreviewUi() {
    }

    public static Intent recipientPreviewIntent(Context context, String eventType,
                                                String entityType, String entityId) {
        return new Intent(context, RecipientPreviewActivity.class)
                .putExtra(RecipientPreviewActivity.EXTRA_EVENT_TYPE, eventType)
                .putExtra(RecipientPreviewActivity.EXTRA_ENTITY_TYPE, entityType)
                .putExtra(RecipientPreviewActivity.EXTRA_ENTITY_ID, entityId);
    }

    public static void showOrderActionPreview(Context context, NotificationRecipientPreview preview,
                                              String entityId, String extraMessage,
                                              Runnable onConfirm) {
        RecipientChannelCounts counts = preview.channelCounts;
        StringBuilder confirmation = new StringBuilder(context.getString(
                R.string.order_notification_channels, preview.customerCount,
                counts == null ? 0 : counts.email, counts == null ? 0 : counts.sms));
        if (extraMessage != null && !extraMessage.isEmpty()) {
            confirmation.append("\n").append(extraMessage);
        }
        if (preview.asOf != null) {
            confirmation.append("\n\n").append(context.getString(R.string.recipients_as_of_note,
                    MenuDateUtils.formatDenverDateTime(preview.asOf)));
        }
        new AlertDialog.Builder(context)
                .setTitle(context.getString(R.string.preview_notification_title,
                        preview.eventType == null ? ""
                                : preview.eventType.replace('_', ' ')))
                .setMessage(confirmation)
                .setNegativeButton(android.R.string.cancel, null)
                .setNeutralButton(R.string.preview_masked_recipients, (ignored, which) ->
                        context.startActivity(recipientPreviewIntent(context, preview.eventType,
                                "ORDER", entityId)))
                .setPositiveButton(R.string.confirm_action, (ignored, which) -> onConfirm.run())
                .show();
    }
}
