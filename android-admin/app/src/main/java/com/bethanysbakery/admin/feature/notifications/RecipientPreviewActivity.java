package com.bethanysbakery.admin.feature.notifications;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.ComponentActivity;
import androidx.lifecycle.ViewModelProvider;

import com.bethanysbakery.admin.R;
import com.bethanysbakery.admin.feature.menus.MenuDateUtils;
import com.bethanysbakery.admin.feature.menus.RecipientChannelCounts;
import com.bethanysbakery.admin.feature.menus.RecipientPreviewItem;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * Shared recipient preview panel. It only reads previewNotificationRecipients; no mutation,
 * retry, audit, or provider side effect happens here. Destinations are masked by the server.
 */
@AndroidEntryPoint
public final class RecipientPreviewActivity extends ComponentActivity {

    public static final String EXTRA_EVENT_TYPE = "eventType";
    public static final String EXTRA_ENTITY_TYPE = "entityType";
    public static final String EXTRA_ENTITY_ID = "entityId";

    private RecipientPreviewViewModel viewModel;
    private TextView title;
    private TextView asOf;
    private TextView count;
    private TextView channels;
    private TextView status;
    private LinearLayout list;
    private Button loadMore;
    private String eventType;
    private String entityType;
    private String entityId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_recipient_preview);

        eventType = getIntent().getStringExtra(EXTRA_EVENT_TYPE);
        entityType = getIntent().getStringExtra(EXTRA_ENTITY_TYPE);
        entityId = getIntent().getStringExtra(EXTRA_ENTITY_ID);
        if (eventType == null || entityType == null || entityId == null) {
            finish();
            return;
        }

        title = findViewById(R.id.previewTitle);
        asOf = findViewById(R.id.previewAsOf);
        count = findViewById(R.id.previewCount);
        channels = findViewById(R.id.previewChannels);
        status = findViewById(R.id.previewStatus);
        list = findViewById(R.id.recipientList);
        loadMore = findViewById(R.id.previewLoadMore);

        viewModel = new ViewModelProvider(this).get(RecipientPreviewViewModel.class);
        loadMore.setOnClickListener(v -> viewModel.loadMore());
        viewModel.getState().observe(this, this::render);
        viewModel.load(eventType, entityType, entityId);
    }

    private void render(RecipientPreviewViewModel.PreviewState state) {
        title.setText(getString(R.string.recipients_preview_title,
                eventLabel(state.eventType == null ? eventType : state.eventType)));
        status.setText("");
        status.setVisibility(View.GONE);
        if (state.channelCounts == null && state.items.isEmpty() && state.loading) {
            status.setText(R.string.loading_recipient_preview);
            status.setVisibility(View.VISIBLE);
        }
        if (state.error != null) {
            status.setText(R.string.recipient_preview_error);
            status.setVisibility(View.VISIBLE);
        }

        if (state.asOf != null) {
            asOf.setText(getString(R.string.recipients_as_of,
                    MenuDateUtils.formatDenverDateTime(state.asOf)));
        }
        count.setText(getString(R.string.recipients_total, state.customerCount));
        RecipientChannelCounts counts = state.channelCounts;
        channels.setText(getString(R.string.recipients_channels,
                counts == null ? 0 : counts.email, counts == null ? 0 : counts.sms));

        list.removeAllViews();
        if (state.items.isEmpty() && !state.loading && state.error == null) {
            TextView none = new TextView(this);
            none.setText(R.string.recipients_none);
            none.setTextSize(14);
            none.setPadding(0, 8, 0, 8);
            list.addView(none);
        } else {
            for (RecipientPreviewItem item : state.items) {
                list.addView(recipientRow(item));
            }
        }
        loadMore.setVisibility(state.hasMore() ? View.VISIBLE : View.GONE);
        loadMore.setEnabled(!state.loading);
        loadMore.setText(state.loading ? getString(R.string.loading_more_recipients)
                : getString(R.string.load_more_recipients));
    }

    private View recipientRow(RecipientPreviewItem item) {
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
            if (sb.length() > 0) sb.append("  \u00b7  ");
            sb.append(item.phoneMasked);
        }
        if (sb.length() == 0) sb.append(getString(R.string.recipient_no_channels));
        dest.setText(sb.toString());
        dest.setTextSize(13);
        dest.setTextColor(0xFF6B3F2A);
        row.addView(dest);

        TextView ch = new TextView(this);
        ch.setText(item.channels == null ? "" : TextUtils.join(", ", item.channels));
        ch.setTextSize(12);
        ch.setTextColor(0xFF6B3F2A);
        row.addView(ch);

        if (item.reasons != null && !item.reasons.isEmpty()) {
            TextView reasons = new TextView(this);
            reasons.setText(getString(R.string.recipient_reasons,
                    TextUtils.join(", ", item.reasons)));
            reasons.setTextSize(12);
            reasons.setTextColor(0xFF6B3F2A);
            row.addView(reasons);
        }
        return row;
    }

    private String eventLabel(String raw) {
        if (raw == null) return "";
        return raw.replace('_', ' ');
    }
}
