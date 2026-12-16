package com.example.demo.mapper;
import com.example.demo.entity.Todo;
import org.apache.ibatis.annotations.Mapper;
import java.util.List;
@Mapper
public interface TodoMapper { 
    void insert(Todo todo);
    List<Todo> selectByUserId(Long userId);
    Todo selectById(Long id);
    void update(Todo todo);
    void deleteById(Long id);

  
}
