package erp.accounts.adapter.web;

import erp.accounts.domain.AccountErrors;
import erp.shared.adapter.web.PublicEndpoint;
import erp.shared.adapter.web.RequirePermission;
import erp.shared.adapter.web.SignedIn;
import erp.shared.application.RefusedException;
import erp.shared.domain.GeneralErrors;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

/** Checks access before Spring reads the body, so a broken body does not hide a missing right. */
class PermissionInterceptor implements HandlerInterceptor {

    private static final Logger log = LoggerFactory.getLogger(PermissionInterceptor.class);

    @Override
    public boolean preHandle(
            HttpServletRequest request, HttpServletResponse response, Object handler) {
        // Anything else than a controller method is a resource, which the filter chain has closed.
        if (!(handler instanceof HandlerMethod endpoint)
                || endpoint.hasMethodAnnotation(PublicEndpoint.class)) {
            return true;
        }
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null
                || !(authentication.getPrincipal() instanceof SignedInPerson person)) {
            throw new RefusedException(GeneralErrors.NOT_SIGNED_IN);
        }
        var signedIn = endpoint.getMethodAnnotation(SignedIn.class);
        if (signedIn != null && signedIn.alsoWithTemporaryPassword()) {
            return true;
        }
        var required = endpoint.getMethodAnnotation(RequirePermission.class);
        if (signedIn == null && required == null) {
            log.error("{} does not say who may call it", endpoint);
            throw new RefusedException(GeneralErrors.NOT_ALLOWED);
        }
        // Checked before the permission: with a temporary password nothing else matters.
        if (person.mustChangePassword()) {
            throw new RefusedException(AccountErrors.PASSWORD_CHANGE_REQUIRED);
        }
        if (required != null && !person.actor().can(required.value())) {
            throw new RefusedException(GeneralErrors.NOT_ALLOWED);
        }
        return true;
    }
}
