package com.sportmate.app.presentation.management;

import androidx.annotation.NonNull;

import com.sportmate.app.domain.common.AppError;
import com.sportmate.app.presentation.common.ErrorMessages;
import com.sportmate.app.presentation.common.UiText;

import java.util.List;

/**
 * User-facing text for a failed management action. Rule violations come back as validation errors
 * with a client-facing message (for example a booking that has not ended yet), which is shown as
 * is; other failures use the app's common error text, which prefers the backend's message.
 */
final class ManagementMessages {
    private ManagementMessages() {
    }

    @NonNull
    static UiText forError(@NonNull AppError error) {
        if (error.getKind() == AppError.Kind.VALIDATION) {
            for (List<String> messages : error.getFieldErrors().values()) {
                if (messages != null && !messages.isEmpty()) {
                    return UiText.raw(messages.get(0));
                }
            }
        }
        return ErrorMessages.toUiText(error);
    }
}
