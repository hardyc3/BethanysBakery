package com.bethanysbakery.admin.feature.menus;

import android.os.Bundle;
import android.text.TextUtils;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.ComponentActivity;

import com.bethanysbakery.admin.R;

/**
 * Shared recipient preview panel. A3 supplies the server preview (eventType, entityType, entityId
 * already resolved); this panel only renders the masked destinations returned by
 * previewNotificationRecipients. The count is authoritative and point-in-time.
 */
public class RecipientPreviewActivity extends ComponentActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_recipient_preview);

        NotificationRecipientPreview preview = (NotificationRecipientPreview) getIntent()
                .getSerializableExtra("preview");
        if (preview == null) {
            finish();
            return;
        }

        TextView title = findViewById(R.id.previewTitle);
        title.setText(getString(R.string.recipients_preview_title, preview.eventType));

        TextView asOf = findViewById(R.id.previewAsOf);
        asOf.setText(getString(R.string.recipients_as_of, preview.asOf));

        TextView count = findViewById(R.id.previewCount);
        count.setText(getString(R.string.recipients_total, preview.customerCount));

        TextView channels = findViewById(R.id.previewChannels);
        channels.setText(getString(R.string.recipients_channels,
                preview.channelCounts == null ? 0 : preview.channelCounts.email,
                preview.channelCounts == null ? 0 : preview.channelCounts.sms));

        LinearLayout list = findViewById(R.id.recipientList);
        if (preview.items == null || preview.items.isEmpty()) {
            TextView none = new TextView(this);
            none.setText(getString(R.string.recipients_none));
            none.setTextSize(14);
            none.setPadding(0, 8, 0, 8);
            list.addView(none);
        } else {
            for (RecipientPreviewItem item : preview.items) {
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.VERTICAL);
                row.setLayoutParams(new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT));
                row.setPadding(16, 10, 16, 10);

                TextView name = new TextView(this);
                name.setText(item.name == null || item.name.isEmpty()
                        ? getString(R.string.recipient_unknown) : item.name);
                name.setTextSize(15);
                name.setTypeface(null, android.graphics.Typeface.BOLD);
                row.addView(name);

                TextView dest = new TextView(this);
                StringBuilder sb = new StringBuilder();
                if (item.emailMasked != null && !item.emailMasked.isEmpty()) {
                    sb.append(item.emailMasked);
                }
                if (item.phoneMasked != null && !item.phoneMasked.isEmpty()) {
                    if (sb.length() > 0) sb.append("  ·  ");
                    sb.append(item.phoneMasked);
                }
                if (sb.length() == 0) sb.append(getString(R.string.recipient_no_channels));
                dest.setText(sb.toString());
                dest.setTextSize(13);
                dest.setTextColor(0xFF6B3F2A);
                row.addView(dest);

                TextView ch = new TextView(this);
                ch.setText(TextUtils.join(", ", item.channels));
                ch.setTextSize(12);
                ch.setTextColor(0xFF6B3F2A);
                row.addView(ch);

                list.addView(row);
            }
        }
    }
}
