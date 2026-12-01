package com.bethanysbakery.admin.feature.pairing;

import java.util.Objects;

public abstract class PairingInputResult {
    private PairingInputResult() { }

    public static final class Valid extends PairingInputResult {
        private final PairingInput input;

        public Valid(PairingInput input) { this.input = input; }

        public PairingInput getInput() { return input; }

        @Override
        public boolean equals(Object other) {
            return other instanceof Valid && Objects.equals(input, ((Valid) other).input);
        }

        @Override
        public int hashCode() { return Objects.hashCode(input); }
    }

    public static final class Invalid extends PairingInputResult {
        private final PairingInputError error;

        public Invalid(PairingInputError error) { this.error = error; }

        public PairingInputError getError() { return error; }

        @Override
        public boolean equals(Object other) {
            return other instanceof Invalid && error == ((Invalid) other).error;
        }

        @Override
        public int hashCode() { return Objects.hashCode(error); }
    }
}
