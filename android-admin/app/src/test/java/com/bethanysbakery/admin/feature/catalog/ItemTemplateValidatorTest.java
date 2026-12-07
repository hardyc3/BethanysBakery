package com.bethanysbakery.admin.feature.catalog;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

class ItemTemplateValidatorTest {
    @Test
    void blocksInvalidTemplateFields() {
        ItemTemplateWrite write = new ItemTemplateWrite(
                "", null, null, null, List.of(" Milk ", "milk"), true,
                List.of(new CustomizationGroupWrite(
                        null, "Toppings", "SINGLE", true, 0, 2, 0,
                        List.of(
                                new CustomizationOptionWrite(null, "Chocolate", -1, true, 0),
                                new CustomizationOptionWrite(null, "Chocolate", 50, true, 1)))));

        assertFalse(ItemTemplateValidator.isValid(write));
        assertTrue(ItemTemplateValidator.validationErrors(write).contains("Name is required"));
        assertTrue(ItemTemplateValidator.validationErrors(write).stream()
                .anyMatch(error -> error.contains("single")));
        assertTrue(ItemTemplateValidator.validationErrors(write).stream()
                .anyMatch(error -> error.contains("duplicate")));
        assertTrue(ItemTemplateValidator.validationErrors(write).stream()
                .anyMatch(error -> error.contains("negative")));
    }

    @Test
    void allowsValidMultiSelectGroup() {
        ItemTemplateWrite write = new ItemTemplateWrite(
                "Cupcake", null, null, null, List.of("Milk"), true,
                List.of(new CustomizationGroupWrite(
                        null, "Toppings", "MULTI", false, 0, 2, 0,
                        List.of(
                                new CustomizationOptionWrite(null, "Chocolate", 50, true, 0),
                                new CustomizationOptionWrite(null, "Sprinkles", 25, true, 1)))));

        assertTrue(ItemTemplateValidator.isValid(write));
    }

    @Test
    void blocksMinSelectionsGreaterThanMaxSelections() {
        ItemTemplateWrite write = new ItemTemplateWrite(
                "Cupcake", null, null, null, List.of(), true,
                List.of(new CustomizationGroupWrite(
                        null, "Toppings", "MULTI", false, 3, 2, 0,
                        List.of(new CustomizationOptionWrite(null, "Chocolate", 0, true, 0)))));

        assertFalse(ItemTemplateValidator.isValid(write));
        assertTrue(ItemTemplateValidator.validationErrors(write).stream()
                .anyMatch(error -> error.contains("min selections greater than max selections")));
    }

    @Test
    void blocksDuplicateOptionNamesCaseInsensitively() {
        ItemTemplateWrite write = new ItemTemplateWrite(
                "Cupcake", null, null, null, List.of(), true,
                List.of(new CustomizationGroupWrite(
                        null, "Toppings", "MULTI", false, 0, 2, 0,
                        List.of(
                                new CustomizationOptionWrite(null, "Chocolate", 0, true, 0),
                                new CustomizationOptionWrite(null, " chocolate ", 25, true, 1)))));

        assertFalse(ItemTemplateValidator.isValid(write));
        assertTrue(ItemTemplateValidator.validationErrors(write).stream()
                .anyMatch(error -> error.contains("duplicate option names")));
    }

    @Test
    void blocksInvalidSelectionTypeAndBlankOptionName() {
        ItemTemplateWrite write = new ItemTemplateWrite(
                "Cupcake", null, null, null, List.of(), true,
                List.of(new CustomizationGroupWrite(
                        null, "Toppings", "CHOICE", false, 0, 1, 0,
                        List.of(new CustomizationOptionWrite(null, " ", 0, true, 0)))));

        assertFalse(ItemTemplateValidator.isValid(write));
        assertTrue(ItemTemplateValidator.validationErrors(write).stream()
                .anyMatch(error -> error.contains("selection type")));
        assertTrue(ItemTemplateValidator.validationErrors(write).stream()
                .anyMatch(error -> error.contains("option name")));
    }
}
