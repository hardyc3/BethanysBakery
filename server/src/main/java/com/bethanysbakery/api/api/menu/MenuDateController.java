package com.bethanysbakery.api.api.menu;

import com.bethanysbakery.api.auth.admin.AdminPrincipal;
import com.bethanysbakery.api.menu.MenuService;
import com.bethanysbakery.api.notification.MenuNotificationService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping
public class MenuDateController {

    private final MenuService service;
    private final MenuNotificationService notifications;

    public MenuDateController(MenuService service, MenuNotificationService notifications) {
        this.service = service;
        this.notifications = notifications;
    }

    @PostMapping("/admin/v1/menus/{menuId}/dates")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(operationId = "addMenuDate")
    public MenuApi.MenuDate addDate(@PathVariable UUID menuId, @Valid @RequestBody MenuApi.MenuDateWrite request,
            @AuthenticationPrincipal AdminPrincipal principal) {
        return service.addDate(menuId, request, principal.adminId());
    }

    @GetMapping("/admin/v1/menu-dates/{menuDateId}")
    @Operation(operationId = "getMenuDate")
    public MenuApi.MenuDate get(@PathVariable UUID menuDateId) {
        return service.getDate(menuDateId);
    }

    @PutMapping("/admin/v1/menu-dates/{menuDateId}")
    @Operation(operationId = "updateMenuDate")
    public MenuApi.MenuDate update(@PathVariable UUID menuDateId, @Valid @RequestBody MenuApi.MenuDateWrite request,
            @AuthenticationPrincipal AdminPrincipal principal) {
        return service.updateDate(menuDateId, request, principal.adminId());
    }

    @DeleteMapping("/admin/v1/menu-dates/{menuDateId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "deleteDraftMenuDate")
    public void deleteDraft(@PathVariable UUID menuDateId, @AuthenticationPrincipal AdminPrincipal principal) {
        service.deleteDraftDate(menuDateId, principal.adminId());
    }

    @PostMapping("/admin/v1/menu-dates/{menuDateId}/cancel")
    @Operation(operationId = "cancelMenuDate")
    public MenuApi.MenuDate cancel(@PathVariable UUID menuDateId,
            @Valid @RequestBody(required = false) MenuApi.CancelRequest request,
            @AuthenticationPrincipal AdminPrincipal principal) {
        return service.cancelDate(menuDateId, request == null ? null : request.reason(), principal.adminId());
    }

    @PostMapping("/admin/v1/menu-dates/{menuDateId}/remind")
    @Operation(operationId = "sendMenuDateReminder")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void remind(@PathVariable UUID menuDateId, @AuthenticationPrincipal AdminPrincipal principal) {
        notifications.sendReminderNow(menuDateId, principal.adminId());
    }
}
