package com.reelbox.web;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

final class NotFound {
    private NotFound() {}

    static ResponseStatusException of() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND);
    }
}
