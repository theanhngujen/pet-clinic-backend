package vn.phsms.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.auth.AuthApi.STAFF_REFRESH;
import static vn.phsms.auth.AuthApi.STAFF_SIGN_OUT;
import static vn.phsms.catalog.CatalogApi.MEDICINES;
import static vn.phsms.customers.CustomersApi.CURRENT_CUSTOMER;
import static vn.phsms.customers.PetsApi.OWN_PETS;
import static vn.phsms.scheduling.SchedulingApi.CLINIC_APPOINTMENTS;
import static vn.phsms.staff.StaffApi.CURRENT_STAFF_MEMBER;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import vn.phsms.support.ApiTest;

class ServeApiDocumentationTest extends ApiTest {

    /** Where the documentation is written, to read how a type is documented without starting the application. */
    private static final Path SERVED_DOCUMENTATION = Path.of("target", "api-docs.json");

    @Test
    void running_api_serves_its_openapi_documentation() throws IOException {
        // given
        var documentationPath = API_DOCUMENTATION;

        // when
        var response = api.get().uri(documentationPath).exchange();

        // then
        var documentation = response.expectStatus()
                .isOk()
                .expectHeader()
                .contentTypeCompatibleWith(MediaType.APPLICATION_JSON)
                .expectBody()
                .jsonPath("$.openapi")
                .value(String.class, version -> assertThat(version).startsWith("3."))
                .jsonPath("$.info.title")
                .isEqualTo("PHSMS API")
                .returnResult()
                .getResponseBody();
        // It is served on one line, which cannot be searched.
        Files.writeString(
                SERVED_DOCUMENTATION,
                JsonMapper.shared().readTree(documentation).toPrettyString());
    }

    /** The format {@code date-time} would promise an offset, which requests are refused for and responses lack. */
    @ParameterizedTest
    @ValueSource(strings = {"BookAppointmentRequest", "AppointmentResponse", "TimeSlotResponse"})
    void date_with_a_time_is_documented_as_a_local_one_without_an_offset(String schema) {
        // given
        var startsAt = "$.components.schemas." + schema + ".properties.startsAt";

        // when
        var response = api.get().uri(API_DOCUMENTATION).exchange();

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath(startsAt + ".type")
                .isEqualTo("string")
                .jsonPath(startsAt + ".format")
                .isEqualTo("date-time-local")
                .jsonPath(startsAt + ".example")
                .isEqualTo("2026-12-20T09:00");
    }

    /** The controller takes it as a servlet cookie, whose own fields would be documented otherwise. */
    @ParameterizedTest
    @ValueSource(strings = {STAFF_REFRESH, STAFF_SIGN_OUT})
    void refresh_token_cookie_of_the_web_app_is_documented_as_a_string(String path) {
        // given
        var cookie = "$.paths['" + path + "'].post.parameters[0]";

        // when
        var response = api.get().uri(API_DOCUMENTATION).exchange();

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath(cookie + ".in")
                .isEqualTo("cookie")
                .jsonPath(cookie + ".name")
                .isEqualTo("phsms_refresh_token")
                .jsonPath(cookie + ".schema.type")
                .isEqualTo("string")
                .jsonPath(cookie + ".schema.properties")
                .doesNotExist();
    }

    /** A client generated from the documentation learns from it which values may be missing. */
    @Test
    void response_carries_every_field_documented_as_required_also_a_null_one() {
        // given
        var customerWithoutName = signedIn(signInCustomer(uniquePhoneNumber()));
        var documented = documentedSchema("CustomerResponse");

        // when
        var customer = bodyOf(customerWithoutName.get().uri(CURRENT_CUSTOMER).exchange());

        // then
        assertThat(requiredFieldsOf(documented)).containsExactlyInAnyOrderElementsOf(customer.propertyNames());
        assertThat(customer.get("name").isNull()).isTrue();
        assertThat(typesOf(documented, "name")).containsExactlyInAnyOrder("string", "null");
        assertThat(typesOf(documented, "phoneNumber")).containsExactly("string");
    }

    @Test
    void record_inside_a_response_is_documented_as_null_when_it_may_be_missing() {
        // given
        var microchip = "microchip";

        // when
        var pet = documentedSchema("PetResponse");

        // then
        assertThat(requiredFieldsOf(pet)).contains(microchip);
        assertThat(pet.at("/properties/" + microchip + "/oneOf").toString())
                .contains("#/components/schemas/MicrochipResponse", "\"null\"");
    }

    /** An Unpaid Invoice has no payment method yet, while a Refund always has one. */
    @Test
    void enum_that_may_be_null_is_documented_with_null_among_its_values() {
        // given
        var paymentMethods = "[\"CASH\",\"BANK_TRANSFER\"]";
        var paymentMethodsOrNull = "[\"CASH\",\"BANK_TRANSFER\",null]";

        // when
        var documentation = documentation();

        // then
        assertThat(schemaIn(documentation, "InvoiceResponse")
                        .at("/properties/paymentMethod/enum")
                        .toString())
                .isEqualTo(paymentMethodsOrNull);
        assertThat(schemaIn(documentation, "RefundResponse")
                        .at("/properties/method/enum")
                        .toString())
                .isEqualTo(paymentMethods);
    }

    @Test
    void field_a_request_may_leave_out_is_not_documented_as_required() {
        // given
        var schema = "EditCustomerDetailsRequest";

        // when
        var edit = documentedSchema(schema);

        // then
        assertThat(requiredFieldsOf(edit)).containsExactlyInAnyOrder("name", "version");
        assertThat(typesOf(edit, "email")).containsExactlyInAnyOrder("string", "null");
    }

    /** The Invoice as staff see it, as its Customer sees it, and its edit each have lines of their own. */
    @Test
    void lines_of_an_invoice_are_documented_with_what_they_charge() {
        // given
        var typeOfLines = "/properties/lines/items/$ref";

        // when
        var documentation = documentation();

        // then
        var forStaff = referencedSchema(
                documentation, schemaIn(documentation, "InvoiceResponse").at(typeOfLines));
        var forCustomer = referencedSchema(
                documentation, schemaIn(documentation, "OwnInvoiceResponse").at(typeOfLines));
        var edited = referencedSchema(
                documentation, schemaIn(documentation, "EditInvoiceRequest").at(typeOfLines));
        assertThat(requiredFieldsOf(forStaff))
                .containsExactlyInAnyOrder(
                        "id", "kind", "name", "priceOverrideReason", "quantity", "unitPrice", "amount");
        assertThat(requiredFieldsOf(forCustomer))
                .containsExactlyInAnyOrder("kind", "name", "quantity", "unitPrice", "amount");
        assertThat(requiredFieldsOf(edited)).containsExactlyInAnyOrder("id", "quantity");
    }

    /** Springdoc numbers equal names in the order it finds them, so a new endpoint would rename others. */
    @Test
    void operations_are_named_after_their_controller_and_method() {
        // given
        var nameWithoutNumber = "[a-z][a-zA-Z]+";

        // when
        var documentation = documentation();

        // then
        var names = documentation
                .get("paths")
                .valueStream()
                .flatMap(JsonNode::valueStream)
                .map(operation -> operation.get("operationId").asString())
                .toList();
        assertThat(names)
                .doesNotHaveDuplicates()
                .allMatch(name -> name.matches(nameWithoutNumber))
                .contains("currentCustomerGet", "customerCreate", "customerFindByPhoneNumber", "ownInvoiceList");
    }

    /** Every endpoint, also one that a later change adds. */
    @Test
    void every_status_of_an_endpoint_is_described() {
        // given
        var descriptionsOfSpringdoc = List.of("OK", "Created", "No Content", "default response");

        // when
        var documentation = documentation();

        // then
        for (var operation : operationsOf(documentation)) {
            var responses = operation.get("responses");
            assertThat(responses
                            .valueStream()
                            .map(response -> response.get("description").asString()))
                    .as(operation.get("operationId").asString())
                    .isNotEmpty()
                    .noneMatch(String::isBlank)
                    .doesNotContainAnyElementsOf(descriptionsOfSpringdoc);
            assertThat(responses.propertyNames())
                    .as(operation.get("operationId").asString())
                    .contains("500");
        }
    }

    @Test
    void success_without_a_body_is_documented_as_204() {
        // given
        var apiPrefix = "/api/";

        // when
        var documentation = documentation();

        // then
        var withoutBody = documentation
                .get("paths")
                .propertyStream()
                .filter(path -> path.getKey().startsWith(apiPrefix))
                .flatMap(path -> path.getValue().valueStream())
                .map(operation -> operation.get("responses"))
                .flatMap(JsonNode::propertyStream)
                .filter(response -> !response.getValue().has("content"))
                .map(Map.Entry::getKey);
        assertThat(withoutBody).isNotEmpty().containsOnly("204");
    }

    @Test
    void refusals_of_an_endpoint_are_documented_with_their_codes_under_their_status() {
        // given
        var bookAtClinic = CLINIC_APPOINTMENTS;

        // when
        var documentation = documentation();

        // then
        var responses = operation(documentation, "post", bookAtClinic).get("responses");
        assertThat(responses.propertyNames()).containsExactly("201", "400", "401", "403", "404", "409", "422", "500");
        assertThat(descriptionOf(responses, "201")).isEqualTo("The record was created.");
        assertThat(descriptionOf(responses, "409"))
                .contains("- `slot-full`: The Time Slot has no place left for the Service Category.")
                .contains("- `pet-already-booked`: ");
        assertThat(descriptionOf(responses, "403"))
                .contains("- `access-denied`: Only CUSTOMER_SERVICE_STAFF may call this.")
                .contains("- `not-your-clinic`: ");
        assertThat(descriptionOf(responses, "422")).startsWith("`time-slot-not-offered`: ");
    }

    @Test
    void only_an_edit_that_carries_a_version_is_documented_as_refused_for_an_outdated_one() {
        // given
        var medicine = MEDICINES + "/{id}";

        // when
        var documentation = documentation();

        // then
        var edit = operation(documentation, "put", medicine).get("responses");
        var create = operation(documentation, "post", MEDICINES).get("responses");
        assertThat(descriptionOf(edit, "409")).startsWith("`concurrent-modification`: ");
        assertThat(create.has("409")).isFalse();
    }

    @Test
    void access_token_is_documented_for_every_endpoint_but_those_open_to_everyone() {
        // given
        var openToEveryone = STAFF_SIGN_IN;

        // when
        var documentation = documentation();

        // then
        var scheme = documentation.at("/components/securitySchemes/accessToken");
        assertThat(scheme.get("type").asString()).isEqualTo("http");
        assertThat(scheme.get("scheme").asString()).isEqualTo("bearer");
        assertThat(operation(documentation, "get", CURRENT_STAFF_MEMBER)
                        .at("/security/0")
                        .has("accessToken"))
                .isTrue();
        var signIn = operation(documentation, "post", openToEveryone);
        assertThat(signIn.has("security")).isFalse();
        assertThat(descriptionOf(signIn.get("responses"), "401")).startsWith("`invalid-credentials`: ");
    }

    @Test
    void refusal_carries_the_fields_documented_for_a_problem() {
        // given
        var invalidMedicine = Map.of("name", " ", "price", 1000);
        var documented = documentedSchema("ProblemResponse");

        // when
        var refused = asFirstAdmin()
                .post()
                .uri(MEDICINES)
                .contentType(MediaType.APPLICATION_JSON)
                .body(invalidMedicine)
                .exchange();

        // then
        var problem = JsonMapper.shared()
                .readTree(refused.expectStatus()
                        .isBadRequest()
                        .expectBody()
                        .returnResult()
                        .getResponseBody());
        assertThat(problem.propertyNames())
                .containsExactlyInAnyOrderElementsOf(
                        documented.get("properties").propertyNames());
        assertThat(requiredFieldsOf(documented)).containsExactlyInAnyOrder("title", "status", "code", "timestamp");
    }

    /** It is for trying the API out, so nothing but the statuses is explained. */
    @Test
    void documentation_has_no_notes_beside_the_statuses() {
        // given
        var titleAndVersion = List.of("title", "version");

        // when
        var documentation = documentation();

        // then
        assertThat(documentation.get("info").propertyNames()).containsExactlyInAnyOrderElementsOf(titleAndVersion);
        assertThat(documentation.at("/servers/0").has("description")).isFalse();
        assertThat(operationsOf(documentation))
                .noneMatch(operation -> operation.has("description") || operation.has("summary"));
    }

    @Test
    void operations_are_grouped_by_the_part_of_their_path_after_the_version() {
        // given
        var apiPrefix = "/api/";

        // when
        var documentation = documentation();

        // then
        for (var path : documentation.get("paths").properties()) {
            if (path.getKey().startsWith(apiPrefix)) {
                var group = path.getKey().split("/")[3];
                assertThat(path.getValue().valueStream().map(operation -> textsOf(operation.get("tags"))))
                        .as(path.getKey())
                        .isNotEmpty()
                        .containsOnly(List.of(group));
            }
        }
        assertThat(textsOf(operation(documentation, "post", STAFF_SIGN_IN).get("tags")))
                .containsExactly("auth");
        assertThat(textsOf(operation(documentation, "get", OWN_PETS).get("tags")))
                .containsExactly("customers");
    }

    @Test
    void swagger_ui_is_served_without_an_access_token() {
        // given
        var page = "/swagger-ui/index.html";

        // when
        var response = api.get().uri(page).exchange();

        // then
        response.expectStatus().isOk().expectHeader().contentTypeCompatibleWith(MediaType.TEXT_HTML);
    }

    /** The dark mode of Swagger UI is in the top bar, which only the standalone layout has. */
    @Test
    void swagger_ui_has_no_top_bar_and_so_no_dark_mode() {
        // given
        var configuration = "/v3/api-docs/swagger-config";

        // when
        var response = api.get().uri(configuration).exchange();

        // then
        response.expectStatus().isOk().expectBody().jsonPath("$.layout").isEqualTo("BaseLayout");
    }

    private static JsonNode operation(JsonNode documentation, String httpMethod, String path) {
        return documentation.get("paths").get(path).get(httpMethod);
    }

    private static List<JsonNode> operationsOf(JsonNode documentation) {
        return documentation
                .get("paths")
                .valueStream()
                .flatMap(JsonNode::valueStream)
                .toList();
    }

    private static String descriptionOf(JsonNode responses, String status) {
        return responses.at("/" + status + "/description").asString();
    }

    private JsonNode documentedSchema(String name) {
        return schemaIn(documentation(), name);
    }

    private static JsonNode bodyOf(ResponseSpec response) {
        return JsonMapper.shared()
                .readTree(response.expectStatus()
                        .isOk()
                        .expectBody()
                        .returnResult()
                        .getResponseBody());
    }

    private static JsonNode schemaIn(JsonNode documentation, String name) {
        return documentation.at("/components/schemas/" + name);
    }

    private static JsonNode referencedSchema(JsonNode documentation, JsonNode reference) {
        return documentation.at(reference.asString().substring(1));
    }

    private static List<String> requiredFieldsOf(JsonNode schema) {
        return textsOf(schema.path("required"));
    }

    /** The types of the field: one, or several in a list. */
    private static List<String> typesOf(JsonNode schema, String field) {
        var type = schema.at("/properties/" + field + "/type");
        return type.isArray() ? textsOf(type) : List.of(type.asString());
    }

    private static List<String> textsOf(JsonNode list) {
        return list.valueStream().map(JsonNode::asString).toList();
    }
}
