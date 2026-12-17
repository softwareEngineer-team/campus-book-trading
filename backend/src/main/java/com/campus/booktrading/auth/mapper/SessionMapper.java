package com.campus.booktrading.auth.mapper;

import com.campus.booktrading.auth.model.CurrentUser;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.Instant;

@Mapper
public interface SessionMapper {

    @Select("SELECT password_hash FROM public.users WHERE email = #{email}")
    String findPasswordHash(@Param("email") String email);

    @Select("""
            SELECT id, username, role, status
            FROM public.users
            WHERE email = #{email} AND password_hash = #{verifiedHash}
            """)
    CurrentUser findVerifiedUser(
            @Param("email") String email,
            @Param("verifiedHash") String verifiedHash
    );

    @Select("""
            SELECT u.id, u.username, u.role, u.status
            FROM public.user_sessions s
            JOIN public.users u ON u.id = s.user_id
            WHERE s.token_digest = #{digest}
              AND s.expires_at > CURRENT_TIMESTAMP
            """)
    CurrentUser findUserByTokenDigest(
            @Param("digest") String digest
    );

    @Select("""
            SELECT id
            FROM public.business_mutex
            WHERE id = 1
            FOR UPDATE
            """)
    Integer lockBusinessWrites();

    @Insert("""
            INSERT INTO public.user_sessions
                (user_id, token_digest, expires_at)
            VALUES
                (#{userId}, #{digest}, #{expiresAt})
            """)
    int insert(
            @Param("userId") long userId,
            @Param("digest") String digest,
            @Param("expiresAt") Instant expiresAt
    );

    @Delete("""
            DELETE FROM public.user_sessions
            WHERE token_digest = #{digest}
            """)
    int deleteByTokenDigest(@Param("digest") String digest);

    @Delete("""
            DELETE FROM public.user_sessions
            WHERE user_id = #{userId}
            """)
    int deleteByUserId(@Param("userId") long userId);
}
