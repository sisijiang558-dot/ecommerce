package com.example.demo.controller;
import com.example.demo.common.Result; 
import com.example.demo.entity.Todo; 
import com.example.demo.service.TodoService;
import jakarta.servlet.http.HttpServletRequest; 
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController @RequestMapping("/api/todos")
public class TodoController {
    private final TodoService todoService;

    TodoController(TodoService todoService) {
        this.todoService = todoService;
    }
    @PostMapping
    public Result<?> create(@RequestBody Todo todo, HttpServletRequest request) { 
        return Result.success(todoService.createTodo(todo, (Long) request.getAttribute("userId"))); }
    @GetMapping
    public Result<List<Todo>> list(HttpServletRequest request) {
         return Result.success(todoService.getUserTodos((Long) request.getAttribute("userId"))); }
    @GetMapping("/{id}")
    public Result<Todo> detail(@PathVariable Long id, HttpServletRequest request) {
         return Result.success(todoService.getTodoById(id, (Long) request.getAttribute("userId"))); }
    @PutMapping("/{id}")
    public Result<?> update(@PathVariable Long id, @RequestBody Todo todo, HttpServletRequest request) { 
        return Result.success(todoService.updateTodo(id, todo, (Long) request.getAttribute("userId"))); }
    @DeleteMapping("/{id}")
    public Result<?> delete(@PathVariable Long id, HttpServletRequest request) { 
        todoService.deleteTodo(id, (Long) request.getAttribute("userId")); return Result.success(null); }
}