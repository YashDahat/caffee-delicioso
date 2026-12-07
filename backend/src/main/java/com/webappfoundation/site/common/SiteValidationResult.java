package com.webappfoundation.site.common;

import java.util.List;

/** Result of a pre-checkout validation: ok + human-readable messages for the form's error bar. */
public record SiteValidationResult(boolean ok, List<String> errors) {

    public static SiteValidationResult of(List<String> errors) {
        return new SiteValidationResult(errors.isEmpty(), List.copyOf(errors));
    }
}
