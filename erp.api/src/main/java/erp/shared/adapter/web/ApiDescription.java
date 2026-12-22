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
import java.util.Set;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springdoc.core.customizers.OperationCustomizer;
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

            describeChunks(api);
            addCodes(
                    api,
                    "RefusalCode",
                    refusalCodes.stream()
                            .flatMap(codes -> codes.values().stream())
                            .distinct()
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

    /** Taken from the annotation that guards the endpoint, so it cannot say anything else. */
    @Bean
    OperationCustomizer describeAccess() {
        return (operation, method) -> {
            var permission = method.getMethodAnnotation(RequirePermission.class);
            var access =
                    permission != null
                            ? "Requires `" + permission.value().code() + "`."
                            : method.hasMethodAnnotation(PublicEndpoint.class)
                                    ? "Needs no session."
                                    : "Requires a session.";
            var description = operation.getDescription();
            operation.setDescription(description == null ? access : description + " " + access);
            return operation;
        };
    }

    /** The class belongs to the application layer, which knows nothing about descriptions. */
    private static void describeChunks(OpenAPI api) {
        api.getComponents()
                .getSchemas()
                .forEach((name, schema) -> {
                    if (name.startsWith("Chunk")) {
                        var properties = ((Schema<?>) schema).getProperties();
                        properties.get("items").setDescription("Objects on this page");
                        properties.get("hasMore").setDescription("There is a next page");
                    }
                });
    }

    /** A named list of codes, so the front end gets one type for it. */
    public static void addCodes(OpenAPI api, String name, List<String> codes) {
        var schema = new StringSchema();
        codes.forEach(schema::addEnumItem);
        api.getComponents().addSchemas(name, schema);
    }

    /** Replaces the type of a property, usually with a list of codes, and keeps its description. */
    public static void property(OpenAPI api, String schema, String name, Schema<?> value) {
        var properties = api.getComponents().getSchemas().get(schema).getProperties();
        value.setDescription(((Schema<?>) properties.get(name)).getDescription());
        properties.put(name, value);
    }

    public static Schema<?> reference(String name) {
        return new Schema<>().$ref("#/components/schemas/" + name);
    }

    /** An object that is always there, but may be null. */
    public static Schema<?> nullableReference(String name) {
        return new Schema<>().anyOf(List.of(reference(name), new Schema<>().types(Set.of("null"))));
    }

    private static Schema<?> problem() {
        var fieldError =
                new ObjectSchema()
                        .addProperty(
                                "field",
                                new StringSchema().description("Name of the field in the request"))
                        .addProperty(
                                "code", reference("RefusalCode").description("Why it was refused"))
                        .addProperty(
                                "limit",
                                new IntegerSchema()
                                        .description(
                                                "The largest number that would be accepted now, only where the caller cannot know it"))
                        .required(List.of("field", "code"));
        return new ObjectSchema()
                .description("The code is missing when status is 5xx")
                .addProperty("status", new IntegerSchema().description("HTTP status"))
                .addProperty("title", new StringSchema().description("Name of the status"))
                .addProperty("code", reference("RefusalCode").description("Why it was refused"))
                .addProperty(
                        "errors",
                        new ArraySchema()
                                .items(fieldError)
                                .description("All fields that caused the refusal, at once"))
                .required(List.of("status"));
    }
}
