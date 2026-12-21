package erp.accounts.adapter.web;

import static erp.shared.adapter.web.ApiDescription.addCodes;
import static erp.shared.adapter.web.ApiDescription.reference;

import erp.accounts.domain.AccountErrors;
import erp.accounts.domain.AccountStatus;
import erp.accounts.domain.Role;
import erp.shared.adapter.web.RefusalCodes;
import erp.shared.domain.Permission;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.media.ArraySchema;
import io.swagger.v3.oas.models.media.Schema;
import java.util.Arrays;
import java.util.List;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Adds what the description cannot learn from types: which texts are codes. */
@Configuration
class AccountsApiDescription {

    @Bean
    RefusalCodes accountRefusalCodes() {
        return RefusalCodes.of(AccountErrors.class);
    }

    @Bean
    OpenApiCustomizer describeAccounts() {
        return api -> {
            addCodes(
                    api,
                    "Permission",
                    Arrays.stream(Permission.values()).map(Permission::code).toList());
            addCodes(api, "Role", Arrays.stream(Role.values()).map(Role::code).toList());
            addCodes(
                    api,
                    "AccountStatus",
                    Arrays.stream(AccountStatus.values()).map(AccountStatus::code).toList());

            property(api, "MeResponse", "permissions", listOf("Permission"));
            for (var schema :
                    List.of(
                            "MeResponse",
                            "AccountResponse",
                            "CreateAccountRequest",
                            "AccountRolesRequest")) {
                property(api, schema, "roles", listOf("Role"));
            }
            property(api, "AccountResponse", "status", reference("AccountStatus"));
            parameter(api, "status", "AccountStatus");
            parameter(api, "role", "Role");
        };
    }

    private static void property(OpenAPI api, String schema, String name, Schema<?> value) {
        var properties = api.getComponents().getSchemas().get(schema).getProperties();
        value.setDescription(((Schema<?>) properties.get(name)).getDescription());
        properties.put(name, value);
    }

    private static void parameter(OpenAPI api, String name, String codes) {
        api.getPaths().get("/api/accounts").getGet().getParameters().stream()
                .filter(parameter -> parameter.getName().equals(name))
                .findFirst()
                .orElseThrow()
                .setSchema(reference(codes));
    }

    private static Schema<?> listOf(String codes) {
        return new ArraySchema().items(reference(codes));
    }
}
