package com.campus.booktrading.listing;

import com.campus.booktrading.auth.mapper.SessionMapper;
import com.campus.booktrading.auth.model.CurrentUser;
import com.campus.booktrading.auth.service.SessionService;
import com.campus.booktrading.common.exception.BusinessException;
import org.springframework.stereotype.Component;

import static com.campus.booktrading.common.response.ErrorCode.*;

@Component
class ListingWriteAccess {
    private final SessionMapper mapper;
    private final SessionService sessions;

    ListingWriteAccess(SessionMapper mapper, SessionService sessions) {
        this.mapper = mapper;
        this.sessions = sessions;
    }

    void lock() {
        if (!Integer.valueOf(1).equals(mapper.lockBusinessWrites())) {
            throw new IllegalStateException("业务锁初始化记录不存在");
        }
    }

    CurrentUser lockAndRequireStudent(String token) {
        lock();
        CurrentUser user = sessions.authenticate(token);
        if (user == null) {
            throw new BusinessException(UNAUTHENTICATED);
        }
        if (!"NORMAL".equals(user.status())) {
            throw new BusinessException(ACCOUNT_BANNED);
        }
        if (!"STUDENT".equals(user.role())) {
            throw new BusinessException(ACCESS_DENIED, "仅学生账号可以发布或管理教材");
        }
        return user;
    }
}
