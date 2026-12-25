package com.kanban;

import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Turns broken rules into a message on the page the user came from. */
@ControllerAdvice
public class ErrorAdvice {

    @ExceptionHandler(Errors.RuleException.class)
    String rule(Errors.RuleException e, HttpServletRequest request, RedirectAttributes flash) {
        flash.addFlashAttribute("error", e.getMessage());
        return back(request);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    String tooLarge(HttpServletRequest request, RedirectAttributes flash) {
        flash.addFlashAttribute("error", "The file is larger than 10 MB.");
        return back(request);
    }

    /** Uses only the path of the Referer header, so it cannot redirect to another site. */
    private String back(HttpServletRequest request) {
        String referer = request.getHeader("Referer");
        String path = referer == null ? null : URI.create(referer).getPath();
        return "redirect:" + (path == null || !path.startsWith("/") || path.startsWith("//") ? "/" : path);
    }
}
