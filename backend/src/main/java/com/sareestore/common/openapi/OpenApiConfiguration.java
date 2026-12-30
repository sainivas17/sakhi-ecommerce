package com.sareestore.common.openapi;

import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;

/**
 * Describes what all endpoints share in the OpenAPI document: the admin access token (SPEC §7.3)
 * and the error body (SPEC §7.1).
 */
@Configuration(proxyBeanMethods = false)
@OpenAPIDefinition(info = @Info(title = "Saree store API", version = "v1"))
@SecurityScheme(
    name = OpenApiConfiguration.ACCESS_TOKEN,
    type = SecuritySchemeType.HTTP,
    scheme = "bearer",
    bearerFormat = "JWT")
public class OpenApiConfiguration {

  private static final String PROBLEM_REF = Components.COMPONENTS_SCHEMAS_REF + ProblemSchema.NAME;

  /** Every request body is a record with this ending. */
  private static final String REQUEST_SUFFIX = "Request";

  /** For {@code @SecurityRequirement} on admin endpoints. */
  public static final String ACCESS_TOKEN = "accessToken";

  @Bean
  OpenApiCustomizer problemDetails() {
    return openApi -> {
      ModelConverters.getInstance(true)
          .readAll(ProblemSchema.class)
          .forEach(openApi.getComponents()::addSchemas);
      openApi.getPaths().values().stream()
          .flatMap(path -> path.readOperations().stream())
          .flatMap(operation -> operation.getResponses().values().stream())
          .map(ApiResponse::getContent)
          .filter(Objects::nonNull)
          .forEach(OpenApiConfiguration::useProblemMediaType);
    };
  }

  /**
   * In a request, leaving out an optional field and sending null mean the same. Saying so lets a
   * form send back the nulls it was given. Works for plain values and lists, which all of these
   * fields are; an optional enum or object would need more than another type.
   */
  @Bean
  OpenApiCustomizer nullableRequestFields() {
    return openApi ->
        openApi.getComponents().getSchemas().keySet().stream()
            .filter(name -> name.endsWith(REQUEST_SUFFIX))
            .forEach(
                name -> allowNullInOptionalFields(openApi.getComponents().getSchemas().get(name)));
  }

  private static void allowNullInOptionalFields(Schema<?> request) {
    List<String> required = Objects.requireNonNullElse(request.getRequired(), List.of());
    request.getProperties().keySet().stream()
        .filter(Predicate.not(required::contains))
        .forEach(name -> request.getProperties().get(name).addType("null"));
  }

  /** The annotations give an error the media type of the endpoint's successful response. */
  private static void useProblemMediaType(Content content) {
    content.values().stream()
        .filter(body -> body.getSchema() != null && PROBLEM_REF.equals(body.getSchema().get$ref()))
        .findFirst()
        .ifPresent(body -> {
          content.clear();
          content.addMediaType(MediaType.APPLICATION_PROBLEM_JSON_VALUE, body);
        });
  }
}
