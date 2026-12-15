package com.bethanysbakery.admin.feature.menus;

import static org.junit.Assert.assertNotNull;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.bethanysbakery.admin.R;

import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class OrdersScreenLayoutTest {
    @Test
    public void ordersScreenExposesDateFiltersRefreshAndListRegions() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
            View layout = LayoutInflater.from(context)
                    .inflate(R.layout.fragment_orders, null, false);

            assertNotNull(layout.findViewById(R.id.ordersDate));
            assertNotNull(layout.findViewById(R.id.ordersRefresh));
            assertNotNull(layout.findViewById(R.id.filterAll));
            assertNotNull(layout.findViewById(R.id.filterToPrep));
            assertNotNull(layout.findViewById(R.id.filterReady));
            assertNotNull(layout.findViewById(R.id.openBakeList));
            assertNotNull(layout.findViewById(R.id.ordersList));
            assertNotNull(layout.findViewById(R.id.ordersStatus));

            View detail = LayoutInflater.from(context)
                    .inflate(R.layout.activity_order_detail, null, false);
            assertNotNull(detail.findViewById(R.id.detailContent));
            assertNotNull(detail.findViewById(R.id.detailActions));
            assertNotNull(detail.findViewById(R.id.detailStatus));

            View recipientPreview = LayoutInflater.from(context)
                    .inflate(R.layout.activity_recipient_preview, null, false);
            assertNotNull(recipientPreview.findViewById(R.id.previewCount));
            assertNotNull(recipientPreview.findViewById(R.id.recipientList));

            View bakeList = LayoutInflater.from(context)
                    .inflate(R.layout.activity_bake_list, null, false);
            assertNotNull(bakeList.findViewById(R.id.bakeListDate));
            assertNotNull(bakeList.findViewById(R.id.bakeListRefresh));
            assertNotNull(bakeList.findViewById(R.id.bakeItems));
        });
    }
}
