package com.campus.booktrading.system.service;

import com.campus.booktrading.common.exception.BusinessException;
import com.campus.booktrading.common.response.ErrorCode;
import com.campus.booktrading.system.mapper.SystemMapper;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class SystemService {

    private final SystemMapper systemMapper;

    public SystemService(SystemMapper systemMapper) {
        this.systemMapper = systemMapper;
    }

    public Map<String, String> status() {
        try {
            if (systemMapper.checkDatabase() != 1) {
                throw new BusinessException(
                        ErrorCode.DATABASE_UNAVAILABLE
                );
            }

            return Map.of(
                    "application", "UP",
                    "database", "UP"
            );
        } catch (DataAccessException exception) {
            throw new BusinessException(
                    ErrorCode.DATABASE_UNAVAILABLE
            );
        }
    }
}