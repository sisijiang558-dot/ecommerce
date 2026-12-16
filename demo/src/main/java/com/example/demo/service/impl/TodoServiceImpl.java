package com.example.demo.service.impl;
import com.example.demo.common.ForbiddenException;
import com.example.demo.common.NotFoundException;
import com.example.demo.entity.Todo; 
import com.example.demo.mapper.TodoMapper; 
import com.example.demo.service.TodoService;
import org.springframework.stereotype.Service;
import java.time.LocalDateTime; 
import java.util.List;
@Service
public class TodoServiceImpl implements TodoService {
    private final TodoMapper todoMapper;
    TodoServiceImpl(TodoMapper todoMapper) {
        this.todoMapper = todoMapper;
    }

    @Override
    public Todo createTodo(Todo todo, Long userId) {
        if (todo.getTitle() == null||todo.getTitle().trim().isEmpty()) 
        throw new IllegalArgumentException("标题不能为空");
        todo.setUserId(userId);
        todo.setStatus(0);
        if (todo.getPriority() == null) {
            todo.setPriority(2);
        } else if (todo.getPriority() < 1 || todo.getPriority() > 3) {
            throw new IllegalArgumentException("优先级只能是1(高)、2(中)、3(低)");}
        todo.setDeleted(0);
        todoMapper.insert(todo);
        return todoMapper.selectById(todo.getId());
    }
    @Override public List<Todo> getUserTodos(Long userId) { return todoMapper.selectByUserId(userId); }
    @Override
    public Todo getTodoById(Long id, Long userId) {
        Todo todo = todoMapper.selectById(id);
        // 不存在（含已逻辑删除）→ 404
        if (todo == null) throw new NotFoundException("待办不存在或已删除");
        // 他人的数据 → 403
        if (!todo.getUserId().equals(userId)) throw new ForbiddenException("无权访问该数据");
        return todo;
    }
    @Override
    public Todo updateTodo(Long id, Todo reqTodo, Long userId) {
    // 1. 先查旧数据：校验存在性 + 防越权
    Todo existing = getTodoById(id, userId);

    // 2. 标题如果传了：去前后空白并判空
    if (reqTodo.getTitle() != null) {
        reqTodo.setTitle(reqTodo.getTitle().strip());
        if (reqTodo.getTitle().isEmpty()) {
            throw new IllegalArgumentException("标题不能为空");
        }
    }

    // 3. 优先级范围校验（1/2/3）
    if (reqTodo.getPriority() != null) {
        if (reqTodo.getPriority() < 1 || reqTodo.getPriority() > 3) {
            throw new IllegalArgumentException("优先级只能是1、2、3");
        }
    }

    // 4. 状态范围校验（0/1）
    if (reqTodo.getStatus() != null) {
        if (reqTodo.getStatus() != 0 && reqTodo.getStatus() != 1) {
            throw new IllegalArgumentException("状态只能是 0 或 1");
        }
        // 0 -> 1：写入完成时间
        if (reqTodo.getStatus() == 1 && existing.getStatus() == 0) {
            reqTodo.setFinishedAt(LocalDateTime.now());
        }
        // 1 -> 0：清空完成时间（依赖 XML 里 status==0 时置 finished_at=NULL）
        if (reqTodo.getStatus() == 0) {
            reqTodo.setFinishedAt(null);
        }
    }

    // 5. 设置路径 id，执行动态更新
    reqTodo.setId(id);
    todoMapper.update(reqTodo);

    // 6. 回查最新完整数据返回
    return todoMapper.selectById(id);
}

    @Override
    public void deleteTodo(Long id, Long userId) {
        // 先校验存在性与归属（不存在 404、越权 403），再做逻辑删除
        getTodoById(id, userId);
        todoMapper.deleteById(id);
    }
}