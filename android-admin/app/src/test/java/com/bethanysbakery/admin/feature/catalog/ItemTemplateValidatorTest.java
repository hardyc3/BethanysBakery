package com.bethanysbakery.admin.feature.catalog;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

class ItemTemplateValidatorTest {
    @Test
    void rejectsNullTemplate() {
        assertFalse(ItemTemplateValidator.isValid(null));
        assertTrue(ItemTemplateValidator.validationErrors(null).contains("Template is required"));
    }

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

    @Test
    void enforcesTextFieldLengthBoundaries() {
        ItemTemplateWrite atLimits = new ItemTemplateWrite(
                "N".repeat(120), "D".repeat(2000), null, "I".repeat(4000),
                List.of(), true, List.of());
        assertTrue(ItemTemplateValidator.isValid(atLimits));

        ItemTemplateWrite overLimits = new ItemTemplateWrite(
                "N".repeat(121), "D".repeat(2001), null, "I".repeat(4001),
                List.of(), true, List.of());
        List<String> errors = ItemTemplateValidator.validationErrors(overLimits);
        assertTrue(errors.contains("Name must be at most 120 characters"));
        assertTrue(errors.contains("Description must be at most 2000 characters"));
        assertTrue(errors.contains("Ingredients must be at most 4000 characters"));
    }

    @Test
    void allowsTwentyUniqueAllergensAndCustomizationGroupsButRejectsTwentyOne() {
        List<String> allergensAtLimit = new ArrayList<>();
        List<CustomizationGroupWrite> groupsAtLimit = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            allergensAtLimit.add("allergen-" + i);
            groupsAtLimit.add(validGroup("Group " + i));
        }
        assertTrue(ItemTemplateValidator.isValid(
                new ItemTemplateWrite("Cupcake", null, null, null,
                        allergensAtLimit, true, groupsAtLimit)));

        allergensAtLimit.add("allergen-20");
        groupsAtLimit.add(validGroup("Group 20"));
        List<String> errors = ItemTemplateValidator.validationErrors(
                new ItemTemplateWrite("Cupcake", null, null, null,
                        allergensAtLimit, true, groupsAtLimit));
        assertTrue(errors.contains("At most 20 allergen tags are allowed"));
        assertTrue(errors.contains("At most 20 customization groups are allowed"));
    }

    @Test
    void doesNotCountDuplicateOrBlankAllergenTagsTowardLimit() {
        List<String> tags = new ArrayList<>();
        for (int i = 0; i < 21; i++) {
            tags.add(i % 2 == 0 ? " Milk " : "milk");
        }
        tags.add(" ");

        assertTrue(ItemTemplateValidator.isValid(
                new ItemTemplateWrite("Cupcake", null, null, null, tags, true, List.of())));
    }

    @Test
    void enforcesOpenApiTextAndCollectionBoundaries() {
        List<String> tags = List.of("A".repeat(61));
        List<CustomizationOptionWrite> options = new ArrayList<>();
        for (int i = 0; i < 51; i++) {
            options.add(new CustomizationOptionWrite(null, "Option " + i, 0, true, i));
        }
        CustomizationGroupWrite group = new CustomizationGroupWrite(
                null, "G".repeat(81), "SINGLE", true, 0, 1, 0, options);

        List<String> errors = ItemTemplateValidator.validationErrors(
                new ItemTemplateWrite("Cupcake", null, null, null, tags, true, List.of(group)));
        assertTrue(errors.stream().anyMatch(error -> error.contains("Allergen tags")));
        assertTrue(errors.stream().anyMatch(error -> error.contains("80 characters")));
        assertTrue(errors.stream().anyMatch(error -> error.contains("at most 50 options")));
        assertTrue(errors.stream().anyMatch(error -> error.contains("required single-select")));
    }

    @Test
    void acceptsOpenApiMaximumAllergenGroupAndOptionLengthsAndCounts() {
        List<CustomizationOptionWrite> options = new ArrayList<>();
        for (int i = 0; i < 50; i++) {
            String index = String.valueOf(i);
            options.add(new CustomizationOptionWrite(
                    null, "Option " + index + " "
                            + "O".repeat(72 - index.length()), 0, true, i));
        }
        CustomizationGroupWrite group = new CustomizationGroupWrite(
                null, "G".repeat(80), "SINGLE", true, 1, 1, 0, options);

        assertTrue(ItemTemplateValidator.isValid(new ItemTemplateWrite(
                "Cupcake", null, null, null, List.of("A".repeat(60)), true, List.of(group))));
    }

    private CustomizationGroupWrite validGroup(String name) {
        return new CustomizationGroupWrite(
                null, name, "MULTI", false, 0, 1, 0,
                List.of(new CustomizationOptionWrite(null, "Option", 0, true, 0)));
    }
}
