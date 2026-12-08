package com.bethanysbakery.admin.feature.catalog;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.view.View;
import android.widget.Button;
import android.widget.EditText;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.concurrent.atomic.AtomicReference;

@RunWith(AndroidJUnit4.class)
public class AllergenTagEditorInstrumentedTest {
    @Test
    public void suggestedAndCustomAllergensCanBeAddedDeduplicatedAndRemoved() {
        AtomicReference<AllergenTagEditor> reference = new AtomicReference<>();
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() ->
                reference.set(new AllergenTagEditor(
                        InstrumentationRegistry.getInstrumentation().getTargetContext(),
                        () -> {})));
        AllergenTagEditor editor = reference.get();

        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            View milkSuggestion = editor.findViewWithTag("suggestion-milk");
            assertNotNull(milkSuggestion);
            milkSuggestion.performClick();

            EditText input = editor.findViewWithTag("allergen-input");
            assertNotNull(input);
            input.setText("House spice");
            Button add = editor.findViewWithTag("add-allergen");
            assertNotNull(add);
            add.performClick();

            input.setText("MILK");
            add.performClick();
        });

        assertEquals(2, editor.getAllergenTags().size());
        assertTrue(editor.getAllergenTags().contains("milk"));
        assertTrue(editor.getAllergenTags().contains("House spice"));

        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            View removeCustom = editor.findViewWithTag("remove-allergen-House spice");
            assertNotNull(removeCustom);
            assertEquals("Remove allergen House spice", removeCustom.getContentDescription());
            removeCustom.performClick();
        });

        assertEquals(1, editor.getAllergenTags().size());
        assertEquals("milk", editor.getAllergenTags().get(0));
    }

    @Test
    public void editorEnforcesTwentyTagsAndSixtyCharacters() {
        AtomicReference<AllergenTagEditor> reference = new AtomicReference<>();
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() ->
                reference.set(new AllergenTagEditor(
                        InstrumentationRegistry.getInstrumentation().getTargetContext(),
                        () -> {})));
        AllergenTagEditor editor = reference.get();
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            editor.addAllergenTag("x".repeat(61));
            assertTrue(editor.getErrorMessage().contains("60"));
            for (int i = 0; i < 21; i++) editor.addAllergenTag("tag-" + i);
        });

        assertEquals(20, editor.getAllergenTags().size());
        assertTrue(editor.getErrorMessage().contains("20"));
    }
}
