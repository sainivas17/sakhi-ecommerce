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
import java.util.ArrayList;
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

  private static final String NULL_TYPE = "null";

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
   * In a request, an optional field can also be sent as null. Saying so lets a form send back the
   * nulls it was given. It means the same as leaving the field out, unless its description says
   * otherwise. Works for plain values, enums and lists; an optional object would need more than
   * another type.
   *
   * <p>An enum that can be null, in a request or a response, must also list null as a value.
   */
  @Bean
  OpenApiCustomizer nullableFields() {
    return openApi -> {
      openApi.getComponents().getSchemas().keySet().stream()
          .filter(name -> name.endsWith(REQUEST_SUFFIX))
          .forEach(
              name -> allowNullInOptionalFields(openApi.getComponents().getSchemas().get(name)));
      for (Schema<?> schema : openApi.getComponents().getSchemas().values()) {
        if (schema.getProperties() != null) {
          for (Schema<?> field : schema.getProperties().values()) {
            listNullInNullableEnum(field);
          }
        }
      }
    };
  }

  private static <T> void listNullInNullableEnum(Schema<T> field) {
    List<T> values = field.getEnum();
    if (values == null || !field.getTypes().contains(NULL_TYPE) || values.contains(null)) {
      return;
    }
    List<T> withNull = new ArrayList<>(values);
    withNull.add(null);
    field.setEnum(withNull);
  }

  private static void allowNullInOptionalFields(Schema<?> request) {
    List<String> required = Objects.requireNonNullElse(request.getRequired(), List.of());
    request.getProperties().keySet().stream()
        .filter(Predicate.not(required::contains))
        .forEach(name -> request.getProperties().get(name).addType(NULL_TYPE));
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
