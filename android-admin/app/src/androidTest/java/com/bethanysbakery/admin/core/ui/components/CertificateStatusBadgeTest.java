package com.bethanysbakery.admin.core.ui.components;

import static org.junit.Assert.assertEquals;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.bethanysbakery.admin.core.security.CertificateStatus;

import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class CertificateStatusBadgeTest {

    @Test
    public void expiringCertificateShowsExactWarning() {
        CertificateStatusBadgeView badge = new CertificateStatusBadgeView(
                InstrumentationRegistry.getInstrumentation().getTargetContext());

        badge.setStatus(CertificateStatus.EXPIRING_SOON);

        assertEquals("Device certificate expiring; re-pair required", badge.getText().toString());
    }
}
