package erp.shared.adapter.web;

import erp.shared.domain.GeneralErrors;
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
import java.util.List;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** What is common to all modules: required fields, the shape of errors and their codes. */
@Configuration
public class ApiDescription {

    @Bean
    RefusalCodes generalRefusalCodes() {
        return RefusalCodes.of(GeneralErrors.class);
    }

    @Bean
    OpenApiCustomizer describeErpApi(List<RefusalCodes> refusalCodes) {
        return api -> {
            api.setInfo(new Info().title("ERP").version("1"));
            api.setServers(List.of(new Server().url("/")));

            // Responses always have all fields, and requests are refused without them.
            api.getComponents().getSchemas().values().stream()
                    .filter(schema -> schema.getProperties() != null)
                    .forEach(schema ->
                            schema.setRequired(List.copyOf(schema.getProperties().keySet())));

            addCodes(
                    api,
                    "RefusalCode",
                    refusalCodes.stream()
                            .flatMap(codes -> codes.values().stream())
                            .sorted()
                            .toList());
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

    /** A named list of codes, so the front end gets one type for it. */
    public static void addCodes(OpenAPI api, String name, List<String> codes) {
        var schema = new StringSchema();
        codes.forEach(schema::addEnumItem);
        api.getComponents().addSchemas(name, schema);
    }

    public static Schema<?> reference(String name) {
        return new Schema<>().$ref("#/components/schemas/" + name);
    }

    private static Schema<?> problem() {
        var fieldError =
                new ObjectSchema()
                        .addProperty("field", new StringSchema())
                        .addProperty("code", reference("RefusalCode"))
                        .required(List.of("field", "code"));
        return new ObjectSchema()
                .description("The code is missing when status is 5xx")
                .addProperty("status", new IntegerSchema())
                .addProperty("title", new StringSchema())
                .addProperty("code", reference("RefusalCode"))
                .addProperty("errors", new ArraySchema().items(fieldError))
                .required(List.of("status"));
    }
}
