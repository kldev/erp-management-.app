package erp.accounts.adapter.web;

import erp.accounts.domain.AccountStatus;
import erp.accounts.domain.Role;
import erp.shared.domain.Permission;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.ArraySchema;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.servers.Server;
import java.util.Arrays;
import java.util.List;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Adds what the description cannot learn from types: known codes and the shape of errors. */
@Configuration
class ApiDescription {

    @Bean
    OpenApiCustomizer describeErpApi() {
        return api -> {
            api.setInfo(new Info().title("ERP").version("1"));
            api.setServers(List.of(new Server().url("/")));

            var permissions = Arrays.stream(Permission.values()).map(Permission::code).toList();
            var roles = Arrays.stream(Role.values()).map(Role::code).toList();
            var statuses = Arrays.stream(AccountStatus.values()).map(AccountStatus::code).toList();
            property(api, "MeResponse", "permissions", codes(permissions));
            for (var schema : List.of("MeResponse", "AccountResponse", "CreateRequest")) {
                property(api, schema, "roles", codes(roles));
            }
            property(api, "RolesRequest", "roles", codes(roles));
            property(api, "AccountResponse", "status", code(statuses));

            api.getComponents().addSchemas("Problem", problem());
            var error =
                    new ApiResponse()
                            .description("Refusal or error")
                            .content(
                                    new Content()
                                            .addMediaType(
                                                    "application/problem+json",
                                                    new MediaType().schema(reference("Problem"))));
            api.getPaths()
                    .values()
                    .forEach(path ->
                            path.readOperations()
                                    .forEach(operation ->
                                            operation
                                                    .getResponses()
                                                    .addApiResponse("default", error)));
        };
    }

    private static void property(OpenAPI api, String schema, String name, Schema<?> value) {
        api.getComponents().getSchemas().get(schema).getProperties().put(name, value);
    }

    private static Schema<?> codes(List<String> values) {
        return new ArraySchema().items(code(values));
    }

    private static Schema<?> code(List<String> values) {
        var schema = new StringSchema();
        values.forEach(schema::addEnumItem);
        return schema;
    }

    private static Schema<?> reference(String name) {
        return new Schema<>().$ref("#/components/schemas/" + name);
    }

    private static Schema<?> problem() {
        var fieldError =
                new ObjectSchema()
                        .addProperty("field", new StringSchema())
                        .addProperty("code", new StringSchema())
                        .required(List.of("field", "code"));
        return new ObjectSchema()
                .addProperty("status", new IntegerSchema())
                .addProperty("title", new StringSchema())
                .addProperty("code", new StringSchema().description("Missing when status is 5xx"))
                .addProperty("errors", new ArraySchema().items(fieldError))
                .required(List.of("status"));
    }
}
