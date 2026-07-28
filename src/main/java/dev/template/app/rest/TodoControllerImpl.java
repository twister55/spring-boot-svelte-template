package dev.template.app.rest;

import dev.template.app.exception.BadRequestException;
import dev.template.app.rest.mapper.TodoMapper;
import dev.template.app.rest.payload.TodoBodyDto;
import dev.template.app.rest.payload.TodoDto;
import dev.template.app.service.TodoService;
import java.util.List;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class TodoControllerImpl implements TodoController {

    private final TodoService todoService;
    private final TodoMapper todoMapper;

    public TodoControllerImpl(TodoService todoService, TodoMapper todoMapper) {
        this.todoService = todoService;
        this.todoMapper = todoMapper;
    }

    @Override
    public List<TodoDto> getTodos() {
        return todoMapper.toDtoList(todoService.getTodos());
    }

    @Override
    public TodoDto getTodo(Long id) {
        return todoMapper.toDto(todoService.getTodo(id));
    }

    @Override
    public TodoDto createTodo(TodoBodyDto todoBodyDto) {
        return todoMapper.toDto(todoService.createTodo(
                todoBodyDto.getTitle(),
                todoBodyDto.getCompleted(),
                todoMapper.toPriority(requireField(todoBodyDto.getPriority(), "priority")),
                // JsonNullable: PUT is a full replace, so an omitted dueDate clears it like an explicit null
                todoBodyDto.getDueDate().orElse(null),
                requireField(todoBodyDto.getTags(), "tags")));
    }

    @Override
    public TodoDto updateTodo(Long id, TodoBodyDto todoBodyDto) {
        return todoMapper.toDto(todoService.updateTodo(
                id,
                todoBodyDto.getTitle(),
                todoBodyDto.getCompleted(),
                todoMapper.toPriority(requireField(todoBodyDto.getPriority(), "priority")),
                // JsonNullable: PUT is a full replace, so an omitted dueDate clears it like an explicit null
                todoBodyDto.getDueDate().orElse(null),
                requireField(todoBodyDto.getTags(), "tags")));
    }

    @Override
    public void deleteTodo(Long id) {
        todoService.deleteTodo(id);
    }

    // The generated DTO pre-fills priority/tags with their schema.yaml defaults when the JSON
    // omits them, so null here can only mean an explicit `"priority": null` — invalid input,
    // since neither field is nullable in the contract.
    private static <T> T requireField(T value, String field) {
        if (value == null) {
            throw new BadRequestException(field + " must not be null");
        }
        return value;
    }
}
