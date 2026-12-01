package com.bethanysbakery.admin.core.ui.components;

import android.annotation.SuppressLint;
import android.content.Context;
import android.util.AttributeSet;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.bethanysbakery.admin.R;
import com.bethanysbakery.admin.core.security.CertificateStatus;

/** Text-first status badge: never relies on colour alone. Platform Views keep this A1 scaffold AppCompat-free. */
@SuppressLint("AppCompatCustomView")
public final class CertificateStatusBadgeView extends TextView {

    public CertificateStatusBadgeView(Context context) {
        super(context);
    }

    public CertificateStatusBadgeView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
    }

    public CertificateStatusBadgeView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    public void setStatus(CertificateStatus status) {
        if (status == null) status = CertificateStatus.EXPIRED;
        switch (status) {
            case VALID:
                setText("Certificate valid");
                setTextColor(ContextCompat.getColor(getContext(), R.color.status_valid));
                break;
            case EXPIRING_SOON:
                setText("Device certificate expiring; re-pair required");
                setTextColor(ContextCompat.getColor(getContext(), R.color.status_warning));
                break;
            case EXPIRED:
            default:
                setText("Certificate expired — re-pair required");
                setTextColor(ContextCompat.getColor(getContext(), R.color.status_error));
                break;
        }
        setTextSize(18f);
    }
}
