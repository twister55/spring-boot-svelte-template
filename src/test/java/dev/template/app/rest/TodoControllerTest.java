package dev.template.app.rest;

import static org.assertj.core.api.Assertions.assertThat;

import dev.template.app.TestBase;
import dev.template.app.rest.payload.ErrorResponseDto;
import dev.template.app.rest.payload.PriorityDto;
import dev.template.app.rest.payload.TodoBodyDto;
import dev.template.app.rest.payload.TodoDto;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

class TodoControllerTest extends TestBase {

    @Autowired
    private TestRestTemplate rest;

    private String uniqueTitle() {
        return "Test todo " + UUID.randomUUID();
    }

    private TodoDto createTodo() {
        return rest.postForObject("/api/v1/todos", new TodoBodyDto(uniqueTitle(), false), TodoDto.class);
    }

    private ResponseEntity<ErrorResponseDto> postRawJson(String json) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return rest.postForEntity("/api/v1/todos", new HttpEntity<>(json, headers), ErrorResponseDto.class);
    }

    // Raw JSON, not TodoBodyDto: the DTO pre-fills priority/tags with their schema defaults,
    // so only a hand-built body can actually omit (or explicitly null) those fields on the wire.
    private TodoDto postRawJsonForTodo(String json) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return rest.postForObject("/api/v1/todos", new HttpEntity<>(json, headers), TodoDto.class);
    }

    @Test
    void createThenAppearsInList() {
        TodoDto created = createTodo();

        ResponseEntity<TodoDto[]> response = rest.getForEntity("/api/v1/todos", TodoDto[].class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(List.of(response.getBody())).extracting(TodoDto::getId).contains(created.getId());
    }

    @Test
    void getReturnsCreatedTodo() {
        TodoDto created = createTodo();

        ResponseEntity<TodoDto> response = rest.getForEntity("/api/v1/todos/{id}", TodoDto.class, created.getId());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getId()).isEqualTo(created.getId());
        assertThat(response.getBody().getTitle()).isEqualTo(created.getTitle());
    }

    @Test
    void getUnknownIdReturns404() {
        ResponseEntity<ErrorResponseDto> response =
                rest.getForEntity("/api/v1/todos/{id}", ErrorResponseDto.class, Long.MAX_VALUE);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(404);
    }

    @Test
    void createValidatesBlankTitle() {
        ResponseEntity<ErrorResponseDto> response =
                rest.postForEntity("/api/v1/todos", new TodoBodyDto("", false), ErrorResponseDto.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(400);
    }

    @Test
    void createValidatesWhitespaceOnlyTitle() {
        ResponseEntity<ErrorResponseDto> response =
                rest.postForEntity("/api/v1/todos", new TodoBodyDto("   ", false), ErrorResponseDto.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(400);
    }

    @Test
    void updateValidatesWhitespaceOnlyTitle() {
        TodoDto created = createTodo();

        ResponseEntity<ErrorResponseDto> response = rest.exchange(
                "/api/v1/todos/{id}",
                HttpMethod.PUT,
                new HttpEntity<>(new TodoBodyDto("   ", false)),
                ErrorResponseDto.class,
                created.getId());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(400);
    }

    @Test
    void createValidatesUnicodeWhitespaceOnlyTitle() {
        ResponseEntity<ErrorResponseDto> response = rest.postForEntity(
                "/api/v1/todos", new TodoBodyDto("　 ", false), ErrorResponseDto.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(400);
    }

    @Test
    void createTrimsTitle() {
        String title = uniqueTitle();

        TodoDto created = rest.postForObject(
                "/api/v1/todos", new TodoBodyDto("  " + title + "  ", false), TodoDto.class);

        assertThat(created.getTitle()).isEqualTo(title);
    }

    @Test
    void createRejectsDuplicateOfTrimmedTitle() {
        TodoDto created = createTodo();

        ResponseEntity<ErrorResponseDto> response = rest.postForEntity(
                "/api/v1/todos", new TodoBodyDto("  " + created.getTitle() + "  ", false), ErrorResponseDto.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(409);
    }

    @Test
    void updateTrimsTitle() {
        TodoDto created = createTodo();
        String updatedTitle = uniqueTitle();

        ResponseEntity<TodoDto> response = rest.exchange(
                "/api/v1/todos/{id}",
                HttpMethod.PUT,
                new HttpEntity<>(new TodoBodyDto("  " + updatedTitle + "  ", false)),
                TodoDto.class,
                created.getId());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getTitle()).isEqualTo(updatedTitle);
    }

    @Test
    void createValidatesTitleTooLong() {
        String tooLong = "a".repeat(256);

        ResponseEntity<ErrorResponseDto> response =
                rest.postForEntity("/api/v1/todos", new TodoBodyDto(tooLong, false), ErrorResponseDto.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(400);
    }

    // maxLength applies to the raw payload: validation runs before the service trims, so padding
    // pushes an otherwise-valid title over the limit.
    @Test
    void createRejectsMaxLengthTitleWithPadding() {
        String maxLengthTitle = (uniqueTitle() + "t".repeat(255)).substring(0, 255);

        ResponseEntity<ErrorResponseDto> response = rest.postForEntity(
                "/api/v1/todos", new TodoBodyDto("  " + maxLengthTitle + "  ", false), ErrorResponseDto.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(400);
    }

    @Test
    void createRejectsDuplicateTitle() {
        TodoDto created = createTodo();

        ResponseEntity<ErrorResponseDto> response = rest.postForEntity(
                "/api/v1/todos", new TodoBodyDto(created.getTitle(), false), ErrorResponseDto.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(409);
    }

    @Test
    void createRejectsDuplicateTitleCaseInsensitively() {
        TodoDto created = createTodo();

        ResponseEntity<ErrorResponseDto> response = rest.postForEntity(
                "/api/v1/todos", new TodoBodyDto(created.getTitle().toUpperCase(), false), ErrorResponseDto.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(409);
    }

    @Test
    void updateRejectsRenameToExistingTitle() {
        TodoDto first = createTodo();
        TodoDto second = createTodo();

        ResponseEntity<ErrorResponseDto> response = rest.exchange(
                "/api/v1/todos/{id}",
                HttpMethod.PUT,
                new HttpEntity<>(new TodoBodyDto(first.getTitle(), false)),
                ErrorResponseDto.class,
                second.getId());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(409);
    }

    // 404 must win over 409: a title conflict on a nonexistent todo is not a conflict
    @Test
    void updateUnknownIdWithConflictingTitleReturns404() {
        TodoDto existing = createTodo();

        ResponseEntity<ErrorResponseDto> response = rest.exchange(
                "/api/v1/todos/{id}",
                HttpMethod.PUT,
                new HttpEntity<>(new TodoBodyDto(existing.getTitle(), false)),
                ErrorResponseDto.class,
                Long.MAX_VALUE);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(404);
    }

    @Test
    void updateAllowsKeepingItsOwnTitle() {
        TodoDto created = createTodo();

        ResponseEntity<TodoDto> response = rest.exchange(
                "/api/v1/todos/{id}",
                HttpMethod.PUT,
                new HttpEntity<>(new TodoBodyDto(created.getTitle(), true)),
                TodoDto.class,
                created.getId());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getCompleted()).isTrue();
    }

    @Test
    void getValidatesNonPositiveId() {
        ResponseEntity<ErrorResponseDto> response =
                rest.getForEntity("/api/v1/todos/{id}", ErrorResponseDto.class, 0);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(400);
    }

    @Test
    void updateValidatesNonPositiveId() {
        ResponseEntity<ErrorResponseDto> response = rest.exchange(
                "/api/v1/todos/{id}",
                HttpMethod.PUT,
                new HttpEntity<>(new TodoBodyDto(uniqueTitle(), false)),
                ErrorResponseDto.class,
                0);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(400);
    }

    @Test
    void deleteValidatesNonPositiveId() {
        ResponseEntity<ErrorResponseDto> response = rest.exchange(
                "/api/v1/todos/{id}", HttpMethod.DELETE, null, ErrorResponseDto.class, 0);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(400);
    }

    @Test
    void updateChangesTitleAndCompleted() {
        TodoDto created = createTodo();

        String updatedTitle = uniqueTitle();
        rest.put("/api/v1/todos/{id}", new HttpEntity<>(new TodoBodyDto(updatedTitle, true)), created.getId());

        ResponseEntity<TodoDto[]> response = rest.getForEntity("/api/v1/todos", TodoDto[].class);
        TodoDto updated = List.of(response.getBody()).stream()
                .filter(dto -> dto.getId().equals(created.getId()))
                .findFirst()
                .orElseThrow();

        assertThat(updated.getTitle()).isEqualTo(updatedTitle);
        assertThat(updated.getCompleted()).isTrue();
    }

    @Test
    void updateUnknownIdReturns404() {
        ResponseEntity<ErrorResponseDto> response = rest.exchange(
                "/api/v1/todos/{id}",
                HttpMethod.PUT,
                new HttpEntity<>(new TodoBodyDto(uniqueTitle(), false)),
                ErrorResponseDto.class,
                Long.MAX_VALUE);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(404);
    }

    @Test
    void deleteRemovesTodoAndIsIdempotentlyNotFoundAfter() {
        TodoDto created = createTodo();

        rest.delete("/api/v1/todos/{id}", created.getId());

        ResponseEntity<ErrorResponseDto> response = rest.exchange(
                "/api/v1/todos/{id}",
                HttpMethod.DELETE,
                null,
                ErrorResponseDto.class,
                created.getId());
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    // framework exceptions must keep their status instead of collapsing into 500
    // (ExceptionHandlers extends ResponseEntityExceptionHandler)
    @Test
    void wrongMethodReturns405WithErrorBody() {
        ResponseEntity<ErrorResponseDto> response =
                rest.exchange("/api/v1/todos", HttpMethod.DELETE, null, ErrorResponseDto.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.METHOD_NOT_ALLOWED);
        assertThat(response.getHeaders().getAllow()).contains(HttpMethod.GET, HttpMethod.POST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(405);
        assertThat(response.getBody().getMessage()).isNotBlank();
    }

    @Test
    void unknownApiPathIsNotFoundAndNotHtml() {
        ResponseEntity<String> response = rest.getForEntity("/api/v1/nope", String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        MediaType contentType = response.getHeaders().getContentType();
        assertThat(contentType).isNotNull();
        assertThat(contentType.toString()).doesNotContain("text/html");
    }

    @Test
    void createDefaultsPriorityTagsAndDueDateWhenOmitted() {
        TodoDto created = postRawJsonForTodo(
                "{\"title\": \"" + uniqueTitle() + "\", \"completed\": false}");

        assertThat(created.getPriority()).isEqualTo(PriorityDto.MEDIUM);
        assertThat(created.getTags()).isEmpty();
        assertThat(created.getDueDate()).isNull();
    }

    @Test
    void createRejectsExplicitNullPriority() {
        ResponseEntity<ErrorResponseDto> response = postRawJson(
                "{\"title\": \"" + uniqueTitle() + "\", \"completed\": false, \"priority\": null}");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(400);
    }

    @Test
    void createRejectsExplicitNullTags() {
        ResponseEntity<ErrorResponseDto> response = postRawJson(
                "{\"title\": \"" + uniqueTitle() + "\", \"completed\": false, \"tags\": null}");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(400);
    }

    // List.of() can't hold a null, so this needs raw JSON: item-level @Size ignores null
    // elements, which used to reach the service and NPE there instead of failing as a 400.
    @Test
    void createRejectsNullTagElement() {
        ResponseEntity<ErrorResponseDto> response = postRawJson(
                "{\"title\": \"" + uniqueTitle() + "\", \"completed\": false, \"tags\": [\"errand\", null]}");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(400);
    }

    @Test
    void createRejectsWhitespaceOnlyTag() {
        TodoBodyDto body = new TodoBodyDto(uniqueTitle(), false).tags(List.of("   "));

        ResponseEntity<ErrorResponseDto> response =
                rest.postForEntity("/api/v1/todos", body, ErrorResponseDto.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(400);
    }

    @Test
    void createTrimsAndDeduplicatesTags() {
        TodoBodyDto body = new TodoBodyDto(uniqueTitle(), false).tags(List.of(" urgent", "urgent ", "urgent", "errand"));

        TodoDto created = rest.postForObject("/api/v1/todos", body, TodoDto.class);

        assertThat(created.getTags()).containsExactly("urgent", "errand");
    }

    @Test
    void createAndUpdateRoundTripPriorityDueDateAndTags() {
        LocalDate dueDate = LocalDate.now().plusDays(3);
        TodoBodyDto body = new TodoBodyDto(uniqueTitle(), false)
                .priority(PriorityDto.HIGH)
                .dueDate(dueDate)
                .tags(List.of("errand", "urgent"));

        TodoDto created = rest.postForObject("/api/v1/todos", body, TodoDto.class);

        assertThat(created.getPriority()).isEqualTo(PriorityDto.HIGH);
        assertThat(created.getDueDate()).isEqualTo(dueDate);
        assertThat(created.getTags()).containsExactly("errand", "urgent");

        LocalDate newDueDate = dueDate.plusDays(1);
        TodoBodyDto updateBody = new TodoBodyDto(created.getTitle(), true)
                .priority(PriorityDto.LOW)
                .dueDate(newDueDate)
                .tags(List.of("done"));

        ResponseEntity<TodoDto> response = rest.exchange(
                "/api/v1/todos/{id}", HttpMethod.PUT, new HttpEntity<>(updateBody), TodoDto.class, created.getId());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getPriority()).isEqualTo(PriorityDto.LOW);
        assertThat(response.getBody().getDueDate()).isEqualTo(newDueDate);
        assertThat(response.getBody().getTags()).containsExactly("done");
    }

    @Test
    void createRejectsTooManyTags() {
        List<String> tooManyTags = IntStream.range(0, 11)
                .mapToObj(i -> "tag" + i)
                .toList();
        TodoBodyDto body = new TodoBodyDto(uniqueTitle(), false).tags(tooManyTags);

        ResponseEntity<ErrorResponseDto> response =
                rest.postForEntity("/api/v1/todos", body, ErrorResponseDto.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(400);
    }

    @Test
    void createRejectsTagTooLong() {
        TodoBodyDto body = new TodoBodyDto(uniqueTitle(), false).tags(List.of("a".repeat(51)));

        ResponseEntity<ErrorResponseDto> response =
                rest.postForEntity("/api/v1/todos", body, ErrorResponseDto.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(400);
    }

    @Test
    void createRejectsInvalidPriorityValue() {
        ResponseEntity<ErrorResponseDto> response = postRawJson(
                "{\"title\": \"" + uniqueTitle() + "\", \"completed\": false, \"priority\": \"URGENT\"}");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(400);
    }

    @Test
    void createRejectsMalformedDueDate() {
        ResponseEntity<ErrorResponseDto> response = postRawJson(
                "{\"title\": \"" + uniqueTitle() + "\", \"completed\": false, \"dueDate\": \"not-a-date\"}");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(400);
    }
}
