package com.example.demo.service;
import com.example.demo.entity.Todo;
import java.util.List;

public interface TodoService {
    Todo createTodo(Todo todo, Long userId);
    List<Todo> getUserTodos(Long userId);
    Todo getTodoById(Long id, Long userId);
    Todo updateTodo(Long id, Todo reqTodo, Long userId);
    void deleteTodo(Long id, Long userId);
}