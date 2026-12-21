package com.reelbox.web;

/** A flash message; category is success, danger, warning or info. */
public record Toast(String category, String message) {

    public String getIcon() {
        return switch (category) {
            case "success" -> "bi-check-circle-fill";
            case "danger" -> "bi-x-circle-fill";
            case "warning" -> "bi-exclamation-triangle-fill";
            default -> "bi-info-circle-fill";
        };
    }
}
