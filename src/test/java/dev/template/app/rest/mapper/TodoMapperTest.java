package dev.template.app.rest.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import dev.template.app.model.Priority;
import dev.template.app.model.Todo;
import dev.template.app.rest.payload.PriorityDto;
import dev.template.app.rest.payload.TodoDto;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

class TodoMapperTest {

    private final TodoMapper mapper = Mappers.getMapper(TodoMapper.class);

    @Test
    void mapsDomainFieldsToDto() {
        OffsetDateTime createdAt = OffsetDateTime.now();
        LocalDate dueDate = LocalDate.now().plusDays(1);
        Todo todo = new Todo(1L, "Buy milk", false, Priority.HIGH, dueDate, List.of("errand"), createdAt);
        TodoDto dto = mapper.toDto(todo);

        assertThat(dto.getId()).isEqualTo(1L);
        assertThat(dto.getTitle()).isEqualTo("Buy milk");
        assertThat(dto.getCompleted()).isFalse();
        assertThat(dto.getPriority()).isEqualTo(PriorityDto.HIGH);
        assertThat(dto.getDueDate()).isEqualTo(dueDate);
        assertThat(dto.getTags()).containsExactly("errand");
        assertThat(dto.getCreatedAt()).isEqualTo(createdAt);
    }
}
