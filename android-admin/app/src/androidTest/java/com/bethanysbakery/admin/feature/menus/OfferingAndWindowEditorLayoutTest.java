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
public class OfferingAndWindowEditorLayoutTest {

    @Test
    public void offeringLayoutProvidesTemplateCustomizationAndWindowControls() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
            View layout = LayoutInflater.from(context)
                    .inflate(R.layout.activity_offering, null, false);

            assertNotNull(layout.findViewById(R.id.templateId));
            assertNotNull(layout.findViewById(R.id.offeringPhoto));
            assertNotNull(layout.findViewById(R.id.chooseOfferingPhoto));
            assertNotNull(layout.findViewById(R.id.customizationContainer));
            assertNotNull(layout.findViewById(R.id.windowContainer));
            assertNotNull(layout.findViewById(R.id.saveOffering));
        });
    }

    @Test
    public void pickupWindowLayoutProvidesEditableFieldsAndActions() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
            LayoutInflater inflater = LayoutInflater.from(context);
            View form = inflater.inflate(R.layout.dialog_pickup_window, null, false);
            View row = inflater.inflate(R.layout.item_pickup_window, null, false);
            View customization = inflater.inflate(
                    R.layout.item_offering_customization_group, null, false);
            View menuEditor = inflater.inflate(R.layout.activity_menu_editor, null, false);

            assertNotNull(form.findViewById(R.id.pickupWindowName));
            assertNotNull(form.findViewById(R.id.pickupWindowStart));
            assertNotNull(form.findViewById(R.id.pickupWindowEnd));
            assertNotNull(form.findViewById(R.id.pickupWindowMaxOrders));
            assertNotNull(row.findViewById(R.id.editPickupWindow));
            assertNotNull(row.findViewById(R.id.deletePickupWindow));
            assertNotNull(customization.findViewById(R.id.customizationGroupEnabled));
            assertNotNull(menuEditor.findViewById(R.id.pickupWindowsContainer));
            assertNotNull(menuEditor.findViewById(R.id.addPickupWindowButton));
        });
    }
}
