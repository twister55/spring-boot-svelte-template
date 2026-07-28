package dev.template.app.service;

import dev.template.app.exception.BadRequestException;
import dev.template.app.exception.ResourceDuplicateException;
import dev.template.app.exception.ResourceNotFoundException;
import dev.template.app.model.Priority;
import dev.template.app.model.Todo;
import dev.template.app.repository.TodoRepository;
import java.time.LocalDate;
import java.util.List;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

@Service
public class TodoService {

    private final TodoRepository todoRepository;

    public TodoService(TodoRepository todoRepository) {
        this.todoRepository = todoRepository;
    }

    public List<Todo> getTodos() {
        return todoRepository.findAll();
    }

    public Todo getTodo(long id) {
        return todoRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Unknown todo id: " + id));
    }

    public Todo createTodo(String title, boolean completed, Priority priority, LocalDate dueDate, List<String> tags) {
        String trimmedTitle = requireNonBlankTitle(title);
        List<String> normalizedTags = normalizeTags(tags);
        try {
            return todoRepository.insert(trimmedTitle, completed, priority, dueDate, normalizedTags);
        } catch (DuplicateKeyException e) {
            throw duplicateTitle(trimmedTitle);
        }
    }

    public Todo updateTodo(long id, String title, boolean completed, Priority priority, LocalDate dueDate, List<String> tags) {
        String trimmedTitle = requireNonBlankTitle(title);
        List<String> normalizedTags = normalizeTags(tags);
        try {
            return todoRepository
                    .update(id, trimmedTitle, completed, priority, dueDate, normalizedTags)
                    .orElseThrow(() -> new ResourceNotFoundException("Unknown todo id: " + id));
        } catch (DuplicateKeyException e) {
            throw duplicateTitle(trimmedTitle);
        }
    }

    public void deleteTodo(long id) {
        if (!todoRepository.delete(id)) {
            throw new ResourceNotFoundException("Unknown todo id: " + id);
        }
    }

    private static String requireNonBlankTitle(String title) {
        // strip(), not trim(): also removes unicode whitespace (nbsp aside, which isn't whitespace)
        String trimmed = title.strip();
        if (trimmed.isEmpty()) {
            throw new BadRequestException("Title must not be blank");
        }
        return trimmed;
    }

    private static List<String> normalizeTags(List<String> tags) {
        // Bean Validation's item-level @Size passes for null elements, so `["a", null]` arrives
        // here intact — reject it up front instead of letting strip() blow up as a 500.
        if (tags.stream().anyMatch(tag -> tag == null || tag.isBlank())) {
            throw new BadRequestException("Tags must not be blank");
        }
        return tags.stream().map(String::strip).distinct().toList();
    }

    private static ResourceDuplicateException duplicateTitle(String title) {
        return new ResourceDuplicateException("Todo with this title already exists: " + title);
    }
}
