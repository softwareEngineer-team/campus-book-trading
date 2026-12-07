package com.campus.booktrading.system.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface SystemMapper {

    @Select("SELECT 1")
    int checkDatabase();
}