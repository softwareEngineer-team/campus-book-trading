-- 校园二手教材交易管理系统：PostgreSQL 17 初始结构
-- 依据：docs/数据库设计说明书_v0.1.md。
-- Flyway负责迁移事务及版本记录，本脚本不自行COMMIT，不使用IF NOT EXISTS掩盖结构冲突。
-- updated_at由后端维护；跨表权限、合法状态转换及联动更新由业务事务校验。
-- 状态组合CHECK使用IS TRUE，防止NULL让条件必填规则意外通过。

-- 1. 用户账号
CREATE TABLE public.users (
    id BIGINT GENERATED ALWAYS AS IDENTITY,
    email VARCHAR(254) NOT NULL,
    username VARCHAR(20) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    role VARCHAR(16) NOT NULL DEFAULT 'STUDENT',
    status VARCHAR(16) NOT NULL DEFAULT 'NORMAL',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_users PRIMARY KEY (id),
    CONSTRAINT uq_users_email UNIQUE (email),
    CONSTRAINT ck_users_email CHECK (
        email ~ '[^[:space:]]' AND email = lower(btrim(email))
    ),
    CONSTRAINT ck_users_username CHECK (
        char_length(username) BETWEEN 2 AND 20 AND username ~ '[^[:space:]]'
    ),
    CONSTRAINT ck_users_password_hash CHECK (password_hash ~ '[^[:space:]]'),
    CONSTRAINT ck_users_role CHECK (role IN ('STUDENT', 'ADMIN')),
    CONSTRAINT ck_users_status CHECK (status IN ('NORMAL', 'BANNED'))
);

-- 2. 邮箱验证：限流、验证码消费及发送状态更新的并发控制由业务服务负责。
CREATE TABLE public.email_verifications (
    id BIGINT GENERATED ALWAYS AS IDENTITY,
    email VARCHAR(254) NOT NULL,
    purpose VARCHAR(24) NOT NULL,
    code_digest VARCHAR(255) NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    failed_attempts SMALLINT NOT NULL DEFAULT 0,
    send_status VARCHAR(24) NOT NULL DEFAULT 'PENDING',
    sending_started_at TIMESTAMPTZ,
    sent_at TIMESTAMPTZ,
    consumed_at TIMESTAMPTZ,
    invalidated_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_email_verifications PRIMARY KEY (id),
    CONSTRAINT ck_email_verifications_email CHECK (
        email ~ '[^[:space:]]' AND email = lower(btrim(email))
    ),
    CONSTRAINT ck_email_verifications_purpose CHECK (
        purpose IN ('REGISTER', 'RESET_PASSWORD')
    ),
    CONSTRAINT ck_email_verifications_digest CHECK (code_digest ~ '[^[:space:]]'),
    CONSTRAINT ck_email_verifications_expiry CHECK (expires_at > created_at),
    CONSTRAINT ck_email_verifications_attempts CHECK (failed_attempts BETWEEN 0 AND 5),
    CONSTRAINT ck_email_verifications_status CHECK (
        send_status IN ('PENDING', 'SENDING', 'ACCEPTED', 'FAILED', 'UNKNOWN')
    ),
    CONSTRAINT ck_email_verifications_claim CHECK ((
        (send_status = 'PENDING' AND sending_started_at IS NULL)
        OR (send_status IN ('SENDING', 'ACCEPTED', 'UNKNOWN')
            AND sending_started_at IS NOT NULL)
        OR send_status = 'FAILED'
    ) IS TRUE),
    CONSTRAINT ck_email_verifications_sent CHECK ((
        (send_status = 'ACCEPTED' AND sent_at IS NOT NULL)
        OR (send_status <> 'ACCEPTED' AND sent_at IS NULL)
    ) IS TRUE),
    CONSTRAINT ck_email_verifications_consumption CHECK (
        (consumed_at IS NULL OR invalidated_at IS NULL)
        AND (consumed_at IS NULL OR (
            send_status = 'ACCEPTED' AND failed_attempts < 5
            AND consumed_at >= created_at AND consumed_at < expires_at
        ))
    ),
    CONSTRAINT ck_email_verifications_times CHECK (
        (sending_started_at IS NULL OR sending_started_at >= created_at)
        AND (sent_at IS NULL OR sent_at >= sending_started_at)
        AND (invalidated_at IS NULL OR invalidated_at >= created_at)
    )
);

-- 3. 登录会话：只保存随机令牌的摘要。
CREATE TABLE public.user_sessions (
    id BIGINT GENERATED ALWAYS AS IDENTITY,
    user_id BIGINT NOT NULL,
    token_digest VARCHAR(255) NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_user_sessions PRIMARY KEY (id),
    CONSTRAINT uq_user_sessions_token UNIQUE (token_digest),
    CONSTRAINT fk_user_sessions_user FOREIGN KEY (user_id)
        REFERENCES public.users (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_user_sessions_token CHECK (token_digest ~ '[^[:space:]]'),
    CONSTRAINT ck_user_sessions_expiry CHECK (expires_at > created_at)
);

-- 4. 教材发布记录
CREATE TABLE public.textbook_listings (
    id BIGINT GENERATED ALWAYS AS IDENTITY,
    seller_id BIGINT NOT NULL,
    title VARCHAR(100) NOT NULL,
    publisher VARCHAR(100) NOT NULL,
    author VARCHAR(100),
    edition VARCHAR(100),
    isbn VARCHAR(32),
    course VARCHAR(100),
    major VARCHAR(100),
    price NUMERIC(12,2) NOT NULL,
    condition VARCHAR(24) NOT NULL,
    description VARCHAR(500),
    status VARCHAR(16) NOT NULL DEFAULT 'ON_SALE',
    withdrawal_type VARCHAR(24),
    withdrawal_reason VARCHAR(1000),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_textbook_listings PRIMARY KEY (id),
    CONSTRAINT uq_textbook_listings_id_seller UNIQUE (id, seller_id),
    CONSTRAINT fk_textbook_listings_seller FOREIGN KEY (seller_id)
        REFERENCES public.users (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_textbook_listings_required_text CHECK (
        title ~ '[^[:space:]]' AND publisher ~ '[^[:space:]]'
    ),
    CONSTRAINT ck_textbook_listings_optional_text CHECK (
        (author IS NULL OR author ~ '[^[:space:]]')
        AND (edition IS NULL OR edition ~ '[^[:space:]]')
        AND (isbn IS NULL OR isbn ~ '[^[:space:]]')
        AND (course IS NULL OR course ~ '[^[:space:]]')
        AND (major IS NULL OR major ~ '[^[:space:]]')
        AND (description IS NULL OR description ~ '[^[:space:]]')
        AND (withdrawal_reason IS NULL OR withdrawal_reason ~ '[^[:space:]]')
    ),
    CONSTRAINT ck_textbook_listings_price CHECK (price >= 0 AND price <> 'NaN'::numeric),
    CONSTRAINT ck_textbook_listings_condition CHECK (
        condition IN ('NEAR_NEW', 'LIGHTLY_USED', 'HEAVILY_USED', 'DAMAGED')
    ),
    CONSTRAINT ck_textbook_listings_status CHECK (
        status IN ('ON_SALE', 'RESERVED', 'SOLD', 'WITHDRAWN')
    ),
    CONSTRAINT ck_textbook_listings_withdrawal CHECK ((
        (status = 'WITHDRAWN' AND withdrawal_type IS NOT NULL AND (
            withdrawal_type = 'SELF'
            OR (withdrawal_type IN ('VIOLATION', 'ACCOUNT_BAN')
                AND withdrawal_reason IS NOT NULL)
        ))
        OR (status <> 'WITHDRAWN'
            AND withdrawal_type IS NULL AND withdrawal_reason IS NULL)
    ) IS TRUE)
);

-- 5. 图片资源：允许临时上传，组合外键保证绑定图片的上传者为教材发布者。
CREATE TABLE public.textbook_photos (
    id BIGINT GENERATED ALWAYS AS IDENTITY,
    uploader_id BIGINT NOT NULL,
    listing_id BIGINT,
    storage_key VARCHAR(255) NOT NULL,
    content_type VARCHAR(32) NOT NULL,
    size_bytes BIGINT NOT NULL,
    is_cover BOOLEAN NOT NULL DEFAULT false,
    sort_order SMALLINT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_textbook_photos PRIMARY KEY (id),
    CONSTRAINT uq_textbook_photos_storage UNIQUE (storage_key),
    CONSTRAINT fk_textbook_photos_uploader FOREIGN KEY (uploader_id)
        REFERENCES public.users (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_textbook_photos_listing_owner FOREIGN KEY (listing_id, uploader_id)
        REFERENCES public.textbook_listings (id, seller_id)
        MATCH SIMPLE ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_textbook_photos_storage CHECK (storage_key ~ '[^[:space:]]'),
    CONSTRAINT ck_textbook_photos_content_type CHECK (
        content_type IN ('image/jpeg', 'image/png')
    ),
    CONSTRAINT ck_textbook_photos_size CHECK (size_bytes BETWEEN 1 AND 5242880),
    CONSTRAINT ck_textbook_photos_binding CHECK ((
        (listing_id IS NULL AND sort_order IS NULL AND is_cover = false)
        OR (listing_id IS NOT NULL AND sort_order IS NOT NULL AND sort_order BETWEEN 1 AND 6)
    ) IS TRUE)
);

-- 6. 预约：跨状态的合法转换和教材联动仍须在后端事务中执行。
CREATE TABLE public.reservations (
    id BIGINT GENERATED ALWAYS AS IDENTITY,
    listing_id BIGINT NOT NULL,
    buyer_id BIGINT NOT NULL,
    seller_id BIGINT NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
    confirmed_at TIMESTAMPTZ,
    rejected_at TIMESTAMPTZ,
    cancelled_at TIMESTAMPTZ,
    completed_at TIMESTAMPTZ,
    cancel_actor_type VARCHAR(16),
    cancel_actor_id BIGINT,
    cancel_reason_code VARCHAR(40),
    cancel_reason VARCHAR(1000),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_reservations PRIMARY KEY (id),
    CONSTRAINT uq_reservations_id_listing UNIQUE (id, listing_id),
    CONSTRAINT fk_reservations_buyer FOREIGN KEY (buyer_id)
        REFERENCES public.users (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_reservations_seller FOREIGN KEY (seller_id)
        REFERENCES public.users (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_reservations_cancel_actor FOREIGN KEY (cancel_actor_id)
        REFERENCES public.users (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_reservations_listing_seller FOREIGN KEY (listing_id, seller_id)
        REFERENCES public.textbook_listings (id, seller_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_reservations_parties CHECK (buyer_id <> seller_id),
    CONSTRAINT ck_reservations_status CHECK (
        status IN ('PENDING', 'CONFIRMED', 'REJECTED', 'CANCELLED', 'COMPLETED')
    ),
    CONSTRAINT ck_reservations_state_times CHECK ((
        (status = 'PENDING' AND confirmed_at IS NULL AND rejected_at IS NULL
            AND cancelled_at IS NULL AND completed_at IS NULL)
        OR (status = 'CONFIRMED' AND confirmed_at IS NOT NULL AND rejected_at IS NULL
            AND cancelled_at IS NULL AND completed_at IS NULL)
        OR (status = 'REJECTED' AND rejected_at IS NOT NULL AND confirmed_at IS NULL
            AND cancelled_at IS NULL AND completed_at IS NULL)
        OR (status = 'CANCELLED' AND cancelled_at IS NOT NULL
            AND rejected_at IS NULL AND completed_at IS NULL)
        OR (status = 'COMPLETED' AND confirmed_at IS NOT NULL AND completed_at IS NOT NULL
            AND rejected_at IS NULL AND cancelled_at IS NULL)
    ) IS TRUE),
    CONSTRAINT ck_reservations_cancel_fields CHECK ((
        (status <> 'CANCELLED' AND cancel_actor_type IS NULL AND cancel_actor_id IS NULL
            AND cancel_reason_code IS NULL AND cancel_reason IS NULL)
        OR (status = 'CANCELLED' AND (
            (cancel_actor_type = 'USER' AND cancel_actor_id IS NOT NULL
                AND cancel_actor_id IN (buyer_id, seller_id)
                AND cancel_reason_code = 'USER_CANCELLED')
            OR (cancel_actor_type = 'ADMIN' AND cancel_actor_id IS NOT NULL
                AND cancel_reason_code = 'ADMIN_VIOLATION_CANCELLED'
                AND cancel_reason IS NOT NULL)
            OR (cancel_actor_type = 'SYSTEM' AND cancel_actor_id IS NULL
                AND cancel_reason_code IN (
                    'OTHER_RESERVATION_ACCEPTED', 'LISTING_SELF_WITHDRAWN',
                    'LISTING_SELF_SOLD', 'LISTING_VIOLATION_WITHDRAWN', 'ACCOUNT_BANNED'
                ) AND cancel_reason IS NOT NULL)
        ))
    ) IS TRUE),
    CONSTRAINT ck_reservations_cancel_reason CHECK (
        cancel_reason IS NULL OR cancel_reason ~ '[^[:space:]]'
    ),
    CONSTRAINT ck_reservations_time_order CHECK (
        (confirmed_at IS NULL OR confirmed_at >= created_at)
        AND (rejected_at IS NULL OR rejected_at >= created_at)
        AND (cancelled_at IS NULL OR cancelled_at >= created_at)
        AND (completed_at IS NULL OR completed_at >= created_at)
        AND (confirmed_at IS NULL OR cancelled_at IS NULL OR cancelled_at >= confirmed_at)
        AND (confirmed_at IS NULL OR completed_at IS NULL OR completed_at >= confirmed_at)
    )
);

-- 7. 文字消息
CREATE TABLE public.chat_messages (
    id BIGINT GENERATED ALWAYS AS IDENTITY,
    reservation_id BIGINT NOT NULL,
    sender_id BIGINT NOT NULL,
    client_message_id UUID NOT NULL,
    content VARCHAR(2000) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_chat_messages PRIMARY KEY (id),
    CONSTRAINT uq_chat_messages_client UNIQUE (reservation_id, sender_id, client_message_id),
    CONSTRAINT uq_chat_messages_reservation_id UNIQUE (reservation_id, id),
    CONSTRAINT fk_chat_messages_reservation FOREIGN KEY (reservation_id)
        REFERENCES public.reservations (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_chat_messages_sender FOREIGN KEY (sender_id)
        REFERENCES public.users (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_chat_messages_content CHECK (
        char_length(content) BETWEEN 1 AND 2000 AND content ~ '[^[:space:]]'
    )
);

-- 8. 已读位置：MATCH SIMPLE允许尚无已读消息时last_read_message_id为空。
CREATE TABLE public.chat_read_cursors (
    reservation_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    last_read_message_id BIGINT,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_chat_read_cursors PRIMARY KEY (reservation_id, user_id),
    CONSTRAINT fk_chat_read_cursors_reservation FOREIGN KEY (reservation_id)
        REFERENCES public.reservations (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_chat_read_cursors_user FOREIGN KEY (user_id)
        REFERENCES public.users (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_chat_read_cursors_message FOREIGN KEY (reservation_id, last_read_message_id)
        REFERENCES public.chat_messages (reservation_id, id)
        MATCH SIMPLE ON DELETE RESTRICT ON UPDATE RESTRICT
);

-- 9. 举报：用户举报不按预约拆分判重。
CREATE TABLE public.reports (
    id BIGINT GENERATED ALWAYS AS IDENTITY,
    reporter_id BIGINT NOT NULL,
    target_type VARCHAR(16) NOT NULL,
    target_listing_id BIGINT,
    target_user_id BIGINT,
    reservation_id BIGINT,
    violation_type VARCHAR(32) NOT NULL,
    reason VARCHAR(1000) NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
    result VARCHAR(24),
    resolution_note VARCHAR(1000),
    handled_by BIGINT,
    handled_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_reports PRIMARY KEY (id),
    CONSTRAINT fk_reports_reporter FOREIGN KEY (reporter_id)
        REFERENCES public.users (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_reports_target_user FOREIGN KEY (target_user_id)
        REFERENCES public.users (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_reports_handler FOREIGN KEY (handled_by)
        REFERENCES public.users (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_reports_listing FOREIGN KEY (target_listing_id)
        REFERENCES public.textbook_listings (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_reports_reservation FOREIGN KEY (reservation_id)
        REFERENCES public.reservations (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_reports_reservation_listing FOREIGN KEY (reservation_id, target_listing_id)
        REFERENCES public.reservations (id, listing_id)
        MATCH SIMPLE ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_reports_target CHECK ((
        (target_type = 'LISTING' AND target_listing_id IS NOT NULL AND target_user_id IS NULL)
        OR (target_type = 'USER' AND target_user_id IS NOT NULL
            AND reservation_id IS NOT NULL AND target_listing_id IS NULL
            AND reporter_id <> target_user_id)
    ) IS TRUE),
    CONSTRAINT ck_reports_violation_type CHECK (
        violation_type IN ('FALSE_LISTING', 'MISLEADING_DESCRIPTION', 'IRRELEVANT_CONTENT',
            'MALICIOUS_TRADING', 'ABUSIVE_COMMUNICATION')
    ),
    CONSTRAINT ck_reports_reason CHECK (reason ~ '[^[:space:]]'),
    CONSTRAINT ck_reports_resolution_text CHECK (
        resolution_note IS NULL OR resolution_note ~ '[^[:space:]]'
    ),
    CONSTRAINT ck_reports_state CHECK ((
        (status = 'PENDING' AND result IS NULL AND resolution_note IS NULL
            AND handled_by IS NULL AND handled_at IS NULL)
        OR (status = 'PROCESSED' AND result IN ('SUBSTANTIATED', 'UNSUBSTANTIATED')
            AND resolution_note IS NOT NULL AND handled_by IS NOT NULL AND handled_at IS NOT NULL)
    ) IS TRUE),
    CONSTRAINT ck_reports_handled_time CHECK (handled_at IS NULL OR handled_at >= created_at)
);

-- 10. 封禁：限时期限按连续24小时计算，历史记录不覆盖。
CREATE TABLE public.ban_records (
    id BIGINT GENERATED ALWAYS AS IDENTITY,
    user_id BIGINT NOT NULL,
    reason VARCHAR(1000) NOT NULL,
    duration_days SMALLINT,
    starts_at TIMESTAMPTZ NOT NULL,
    ends_at TIMESTAMPTZ,
    imposed_by BIGINT NOT NULL,
    released_at TIMESTAMPTZ,
    release_type VARCHAR(16),
    released_by BIGINT,
    release_reason VARCHAR(1000),
    CONSTRAINT pk_ban_records PRIMARY KEY (id),
    CONSTRAINT fk_ban_records_user FOREIGN KEY (user_id)
        REFERENCES public.users (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_ban_records_imposed_by FOREIGN KEY (imposed_by)
        REFERENCES public.users (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_ban_records_released_by FOREIGN KEY (released_by)
        REFERENCES public.users (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_ban_records_reason CHECK (reason ~ '[^[:space:]]'),
    CONSTRAINT ck_ban_records_duration CHECK ((
        (duration_days IS NULL AND ends_at IS NULL)
        OR (duration_days IN (1, 3, 7, 30) AND ends_at IS NOT NULL
            AND ends_at = starts_at + duration_days * INTERVAL '24 hours')
    ) IS TRUE),
    CONSTRAINT ck_ban_records_release_text CHECK (
        release_reason IS NULL OR release_reason ~ '[^[:space:]]'
    ),
    CONSTRAINT ck_ban_records_release CHECK ((
        (released_at IS NULL AND release_type IS NULL
            AND released_by IS NULL AND release_reason IS NULL)
        OR (released_at IS NOT NULL AND released_at >= starts_at AND (
            (release_type = 'AUTO' AND duration_days IS NOT NULL AND ends_at IS NOT NULL
                AND released_at >= ends_at AND released_by IS NULL AND release_reason IS NULL)
            OR (release_type = 'MANUAL' AND released_by IS NOT NULL AND release_reason IS NOT NULL)
        ))
    ) IS TRUE)
);

-- 11. 管理审计：多态对象是否存在、管理员角色及举报关联由后端校验。
CREATE TABLE public.moderation_records (
    id BIGINT GENERATED ALWAYS AS IDENTITY,
    operation_id UUID NOT NULL,
    administrator_id BIGINT,
    actor_type VARCHAR(16) NOT NULL,
    action_type VARCHAR(32) NOT NULL,
    target_type VARCHAR(24) NOT NULL,
    target_id BIGINT NOT NULL,
    report_id BIGINT,
    reason VARCHAR(1000),
    details JSONB NOT NULL DEFAULT '{}'::jsonb,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_moderation_records PRIMARY KEY (id),
    CONSTRAINT fk_moderation_records_administrator FOREIGN KEY (administrator_id)
        REFERENCES public.users (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_moderation_records_report FOREIGN KEY (report_id)
        REFERENCES public.reports (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_moderation_records_actor CHECK ((
        (actor_type = 'ADMIN' AND administrator_id IS NOT NULL)
        OR (actor_type = 'SYSTEM' AND administrator_id IS NULL)
    ) IS TRUE),
    CONSTRAINT ck_moderation_records_action CHECK (
        action_type IN ('LISTING_WITHDRAW', 'RESERVATION_CANCEL', 'ACCOUNT_BAN',
            'ACCOUNT_UNBAN', 'ACCOUNT_AUTO_UNBAN', 'REPORT_RESOLVE', 'REPORT_CHAT_VIEW')
    ),
    CONSTRAINT ck_moderation_records_target CHECK (
        target_type IN ('LISTING', 'RESERVATION', 'USER', 'REPORT')
    ),
    CONSTRAINT ck_moderation_records_reason CHECK (
        (reason IS NULL OR reason ~ '[^[:space:]]')
        AND (action_type NOT IN ('LISTING_WITHDRAW', 'RESERVATION_CANCEL',
            'ACCOUNT_BAN', 'ACCOUNT_UNBAN', 'REPORT_RESOLVE') OR reason IS NOT NULL)
    ),
    CONSTRAINT ck_moderation_records_chat_report CHECK (
        action_type <> 'REPORT_CHAT_VIEW' OR report_id IS NOT NULL
    ),
    CONSTRAINT ck_moderation_records_details CHECK (jsonb_typeof(details) = 'object')
);

-- 12. 业务通知：后台任务领取、超时恢复和结果写回须校验processing_token。
CREATE TABLE public.notification_records (
    id BIGINT GENERATED ALWAYS AS IDENTITY,
    event_id UUID NOT NULL,
    recipient_id BIGINT NOT NULL,
    recipient_email VARCHAR(254) NOT NULL,
    notification_type VARCHAR(40) NOT NULL,
    subject VARCHAR(200) NOT NULL,
    body TEXT NOT NULL,
    status VARCHAR(24) NOT NULL DEFAULT 'PENDING',
    attempt_count INTEGER NOT NULL DEFAULT 0,
    next_attempt_at TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP,
    processing_started_at TIMESTAMPTZ,
    processing_token UUID,
    accepted_at TIMESTAMPTZ,
    last_attempt_finished_at TIMESTAMPTZ,
    provider_message_id VARCHAR(255),
    last_error_code VARCHAR(64),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_notification_records PRIMARY KEY (id),
    CONSTRAINT uq_notification_records_event UNIQUE (event_id, recipient_id, notification_type),
    CONSTRAINT fk_notification_records_recipient FOREIGN KEY (recipient_id)
        REFERENCES public.users (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_notification_records_text CHECK (
        recipient_email ~ '[^[:space:]]' AND subject ~ '[^[:space:]]'
        AND body ~ '[^[:space:]]'
        AND (provider_message_id IS NULL OR provider_message_id ~ '[^[:space:]]')
        AND (last_error_code IS NULL OR last_error_code ~ '[^[:space:]]')
    ),
    CONSTRAINT ck_notification_records_type CHECK (
        notification_type IN ('RESERVATION_CREATED', 'RESERVATION_ACCEPTED',
            'RESERVATION_REJECTED', 'RESERVATION_CANCELLED', 'RESERVATION_COMPLETED',
            'REPORT_RESOLVED', 'LISTING_WITHDRAWN', 'RESERVATION_MOD_CANCELLED',
            'ACCOUNT_BANNED', 'ACCOUNT_UNBANNED')
    ),
    CONSTRAINT ck_notification_records_attempts CHECK (attempt_count BETWEEN 0 AND 4),
    CONSTRAINT ck_notification_records_state CHECK ((
        (status = 'PENDING' AND attempt_count = 0 AND next_attempt_at IS NOT NULL
            AND processing_started_at IS NULL AND processing_token IS NULL
            AND accepted_at IS NULL AND last_attempt_finished_at IS NULL)
        OR (status = 'SENDING' AND attempt_count BETWEEN 1 AND 4
            AND processing_started_at IS NOT NULL AND processing_token IS NOT NULL
            AND accepted_at IS NULL)
        OR (status = 'ACCEPTED' AND attempt_count BETWEEN 1 AND 4
            AND processing_started_at IS NOT NULL AND processing_token IS NULL
            AND accepted_at IS NOT NULL AND last_attempt_finished_at IS NOT NULL
            AND next_attempt_at IS NULL)
        OR (status = 'FAILED' AND attempt_count BETWEEN 1 AND 4
            AND processing_started_at IS NOT NULL AND processing_token IS NULL
            AND accepted_at IS NULL AND last_attempt_finished_at IS NOT NULL
            AND last_error_code IS NOT NULL
            AND (attempt_count < 4 OR next_attempt_at IS NULL))
        OR (status = 'UNKNOWN' AND attempt_count BETWEEN 1 AND 4
            AND processing_started_at IS NOT NULL AND processing_token IS NULL
            AND accepted_at IS NULL AND last_attempt_finished_at IS NOT NULL
            AND last_error_code IS NOT NULL AND next_attempt_at IS NULL)
    ) IS TRUE),
    CONSTRAINT ck_notification_records_time_order CHECK (
        (processing_started_at IS NULL OR processing_started_at >= created_at)
        AND (accepted_at IS NULL OR accepted_at >= processing_started_at)
        AND (last_attempt_finished_at IS NULL OR last_attempt_finished_at >= created_at)
        AND (status NOT IN ('ACCEPTED', 'FAILED', 'UNKNOWN')
            OR last_attempt_finished_at >= processing_started_at)
        AND (status <> 'FAILED' OR next_attempt_at IS NULL
            OR next_attempt_at >= last_attempt_finished_at)
    )
);

-- 13. 幂等结果：只保存与业务同事务提交的成功结果，不保存认证秘密。
CREATE TABLE public.idempotency_records (
    id BIGINT GENERATED ALWAYS AS IDENTITY,
    user_id BIGINT NOT NULL,
    request_scope VARCHAR(160) NOT NULL,
    request_key VARCHAR(128) NOT NULL,
    request_digest CHAR(64) NOT NULL,
    resource_type VARCHAR(24),
    resource_id BIGINT,
    response_status SMALLINT NOT NULL,
    response_body JSONB NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_idempotency_records PRIMARY KEY (id),
    CONSTRAINT uq_idempotency_records_request UNIQUE (user_id, request_scope, request_key),
    CONSTRAINT fk_idempotency_records_user FOREIGN KEY (user_id)
        REFERENCES public.users (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_idempotency_records_text CHECK (
        request_scope ~ '[^[:space:]]' AND request_key ~ '[^[:space:]]'
        AND (resource_type IS NULL OR resource_type ~ '[^[:space:]]')
    ),
    CONSTRAINT ck_idempotency_records_digest CHECK (request_digest ~ '^[0-9a-f]{64}$'),
    CONSTRAINT ck_idempotency_records_resource CHECK (
        (resource_type IS NULL AND resource_id IS NULL)
        OR (resource_type IS NOT NULL AND resource_id IS NOT NULL)
    ),
    CONSTRAINT ck_idempotency_records_response CHECK (
        response_status BETWEEN 200 AND 299 AND jsonb_typeof(response_body) = 'object'
    ),
    CONSTRAINT ck_idempotency_records_expiry CHECK (expires_at > created_at)
);

-- 14. 业务互斥：后端必须先锁定此行，再按固定顺序检查及更新业务对象。
CREATE TABLE public.business_mutex (
    id SMALLINT NOT NULL,
    name VARCHAR(64) NOT NULL,
    CONSTRAINT pk_business_mutex PRIMARY KEY (id),
    CONSTRAINT ck_business_mutex_id CHECK (id = 1),
    CONSTRAINT ck_business_mutex_name CHECK (name = 'GLOBAL_BUSINESS_WRITE')
);

-- 部分唯一索引：不限制合法的历史记录。
CREATE UNIQUE INDEX uq_reservations_active_buyer
    ON public.reservations (listing_id, buyer_id)
    WHERE status IN ('PENDING', 'CONFIRMED');
CREATE UNIQUE INDEX uq_reservations_confirmed_listing
    ON public.reservations (listing_id) WHERE status = 'CONFIRMED';
CREATE UNIQUE INDEX uq_textbook_photos_cover
    ON public.textbook_photos (listing_id) WHERE listing_id IS NOT NULL AND is_cover = true;
CREATE UNIQUE INDEX uq_textbook_photos_order
    ON public.textbook_photos (listing_id, sort_order) WHERE listing_id IS NOT NULL;
CREATE UNIQUE INDEX uq_reports_pending_listing
    ON public.reports (reporter_id, target_listing_id)
    WHERE status = 'PENDING' AND target_type = 'LISTING';
CREATE UNIQUE INDEX uq_reports_pending_user
    ON public.reports (reporter_id, target_user_id)
    WHERE status = 'PENDING' AND target_type = 'USER';
CREATE UNIQUE INDEX uq_ban_records_unreleased_user
    ON public.ban_records (user_id) WHERE released_at IS NULL;

-- 查询索引：主键和普通UNIQUE约束已经提供的索引不重复创建。
CREATE INDEX idx_email_verifications_email_purpose_created
    ON public.email_verifications (email, purpose, created_at DESC);
CREATE INDEX idx_user_sessions_user ON public.user_sessions (user_id);
CREATE INDEX idx_user_sessions_expiry ON public.user_sessions (expires_at);
CREATE INDEX idx_textbook_listings_public_price
    ON public.textbook_listings (price, id) WHERE status IN ('ON_SALE', 'RESERVED');
CREATE INDEX idx_textbook_listings_seller_status_created
    ON public.textbook_listings (seller_id, status, created_at DESC);
CREATE INDEX idx_textbook_listings_pricing
    ON public.textbook_listings (title, publisher) WHERE status = 'ON_SALE';
CREATE INDEX idx_textbook_photos_temporary_created
    ON public.textbook_photos (created_at) WHERE listing_id IS NULL;
CREATE INDEX idx_reservations_listing_status ON public.reservations (listing_id, status, id);
CREATE INDEX idx_reservations_buyer_created ON public.reservations (buyer_id, created_at DESC);
CREATE INDEX idx_reservations_seller_created ON public.reservations (seller_id, created_at DESC);
CREATE INDEX idx_chat_read_cursors_user ON public.chat_read_cursors (user_id, reservation_id);
CREATE INDEX idx_reports_reporter_created ON public.reports (reporter_id, created_at DESC);
CREATE INDEX idx_reports_status_created ON public.reports (status, created_at);
CREATE INDEX idx_ban_records_user_started ON public.ban_records (user_id, starts_at DESC);
CREATE INDEX idx_ban_records_due ON public.ban_records (ends_at)
    WHERE released_at IS NULL AND ends_at IS NOT NULL;
CREATE INDEX idx_moderation_records_target_created
    ON public.moderation_records (target_type, target_id, created_at DESC);
CREATE INDEX idx_moderation_records_operation ON public.moderation_records (operation_id);
CREATE INDEX idx_moderation_records_report ON public.moderation_records (report_id);
CREATE INDEX idx_notification_records_due ON public.notification_records (next_attempt_at, id)
    WHERE status IN ('PENDING', 'FAILED') AND next_attempt_at IS NOT NULL;
CREATE INDEX idx_notification_records_processing ON public.notification_records (processing_started_at)
    WHERE status = 'SENDING';
CREATE INDEX idx_idempotency_records_expiry ON public.idempotency_records (expires_at);

-- 表及字段注释
COMMENT ON TABLE public.users IS '用户账号；买家和卖家是学生的业务身份，不是独立账号角色';
COMMENT ON COLUMN public.users.id IS '用户编号';
COMMENT ON COLUMN public.users.email IS '去首尾空格并转小写后的学校邮箱，唯一';
COMMENT ON COLUMN public.users.username IS '2至20字符展示名，不要求唯一';
COMMENT ON COLUMN public.users.password_hash IS '带盐和参数的安全密码哈希编码，禁止保存明文密码';
COMMENT ON COLUMN public.users.role IS 'STUDENT学生，ADMIN管理员';
COMMENT ON COLUMN public.users.status IS 'NORMAL正常，BANNED封禁';
COMMENT ON COLUMN public.users.created_at IS '创建时间';
COMMENT ON COLUMN public.users.updated_at IS '最近更新时间，由后端维护';

COMMENT ON TABLE public.email_verifications IS '注册及密码重置验证；用途隔离，验证码仅保存带密钥摘要';
COMMENT ON COLUMN public.email_verifications.id IS '验证记录编号';
COMMENT ON COLUMN public.email_verifications.email IS '与用户表相同规范的邮箱，注册前不关联用户';
COMMENT ON COLUMN public.email_verifications.purpose IS 'REGISTER注册，RESET_PASSWORD重置密码';
COMMENT ON COLUMN public.email_verifications.code_digest IS '绑定记录编号、邮箱及用途的带密钥摘要';
COMMENT ON COLUMN public.email_verifications.expires_at IS '验证码有效期截止时间，后端默认配置为5分钟';
COMMENT ON COLUMN public.email_verifications.failed_attempts IS '验证错误次数，达到5次后不可继续使用';
COMMENT ON COLUMN public.email_verifications.send_status IS 'PENDING待发、SENDING发送中、ACCEPTED已接受、FAILED失败、UNKNOWN未知';
COMMENT ON COLUMN public.email_verifications.sending_started_at IS '领取发送任务时间；发送中满60秒无结果时由后端恢复';
COMMENT ON COLUMN public.email_verifications.sent_at IS '邮件服务明确接受时间，不代表送达';
COMMENT ON COLUMN public.email_verifications.consumed_at IS '验证码成功消费时间；与注册或重置密码同事务提交';
COMMENT ON COLUMN public.email_verifications.invalidated_at IS '验证码作废时间';
COMMENT ON COLUMN public.email_verifications.created_at IS '创建时间；发送限流按此时间统计，至少保留一小时';

COMMENT ON TABLE public.user_sessions IS '服务端登录会话；退出、重置密码或封禁时按规则撤销';
COMMENT ON COLUMN public.user_sessions.id IS '会话编号';
COMMENT ON COLUMN public.user_sessions.user_id IS '关联用户';
COMMENT ON COLUMN public.user_sessions.token_digest IS '安全随机会话令牌摘要，唯一';
COMMENT ON COLUMN public.user_sessions.expires_at IS '固定到期时间，由后端默认设置为创建后2小时';
COMMENT ON COLUMN public.user_sessions.created_at IS '创建时间';

COMMENT ON TABLE public.textbook_listings IS '一本实物教材对应一条发布记录，不设库存；终态记录不重新上架';
COMMENT ON COLUMN public.textbook_listings.id IS '教材发布编号';
COMMENT ON COLUMN public.textbook_listings.seller_id IS '发布学生编号';
COMMENT ON COLUMN public.textbook_listings.title IS '教材名称，包含分册信息';
COMMENT ON COLUMN public.textbook_listings.publisher IS '出版社';
COMMENT ON COLUMN public.textbook_listings.author IS '作者或主编，未填写存NULL';
COMMENT ON COLUMN public.textbook_listings.edition IS '教材版本，未填写存NULL';
COMMENT ON COLUMN public.textbook_listings.isbn IS 'ISBN，允许缺失及重复';
COMMENT ON COLUMN public.textbook_listings.course IS '用户自行输入的适用课程，缺失存NULL';
COMMENT ON COLUMN public.textbook_listings.major IS '用户自行输入的适用专业，缺失存NULL';
COMMENT ON COLUMN public.textbook_listings.price IS '人民币元，允许0元；输入小数位数由后端先行校验';
COMMENT ON COLUMN public.textbook_listings.condition IS 'NEAR_NEW几乎全新、LIGHTLY_USED轻微使用、HEAVILY_USED明显使用、DAMAGED存在破损';
COMMENT ON COLUMN public.textbook_listings.description IS '使用情况说明，最多500字符';
COMMENT ON COLUMN public.textbook_listings.status IS 'ON_SALE在售、RESERVED已预约、SOLD已售出、WITHDRAWN已下架';
COMMENT ON COLUMN public.textbook_listings.withdrawal_type IS '仅下架时填写：SELF主动、VIOLATION违规、ACCOUNT_BAN封禁';
COMMENT ON COLUMN public.textbook_listings.withdrawal_reason IS '下架说明；违规或封禁下架必须填写';
COMMENT ON COLUMN public.textbook_listings.created_at IS '发布时间';
COMMENT ON COLUMN public.textbook_listings.updated_at IS '最近更新时间，由后端维护';

COMMENT ON TABLE public.textbook_photos IS '教材图片及临时资源；至少一张图片和一张封面由发布、编辑事务保证';
COMMENT ON COLUMN public.textbook_photos.id IS '图片资源编号';
COMMENT ON COLUMN public.textbook_photos.uploader_id IS '上传用户，绑定后必须是教材发布者';
COMMENT ON COLUMN public.textbook_photos.listing_id IS '关联教材；NULL表示未绑定临时图片';
COMMENT ON COLUMN public.textbook_photos.storage_key IS '相对存储根目录的内部资源标识，不作为公开磁盘路径返回';
COMMENT ON COLUMN public.textbook_photos.content_type IS 'image/jpeg或image/png，文件真实内容由后端检查';
COMMENT ON COLUMN public.textbook_photos.size_bytes IS '实际文件字节数，最大5 MiB';
COMMENT ON COLUMN public.textbook_photos.is_cover IS '是否为封面，同教材最多一张';
COMMENT ON COLUMN public.textbook_photos.sort_order IS '绑定后为1至6，同教材内唯一；临时图片为空';
COMMENT ON COLUMN public.textbook_photos.created_at IS '上传时间，供临时资源清理使用';

COMMENT ON TABLE public.reservations IS '预约及交易全过程；不设置独立订单，不设置自动超时';
COMMENT ON COLUMN public.reservations.id IS '预约编号';
COMMENT ON COLUMN public.reservations.listing_id IS '教材发布编号';
COMMENT ON COLUMN public.reservations.buyer_id IS '买家用户编号';
COMMENT ON COLUMN public.reservations.seller_id IS '卖家编号，组合外键保证与教材发布者一致';
COMMENT ON COLUMN public.reservations.status IS 'PENDING待确认、CONFIRMED已确认、REJECTED已拒绝、CANCELLED已取消、COMPLETED已完成';
COMMENT ON COLUMN public.reservations.confirmed_at IS '曾确认时间；取消或完成后保留，用于历史私聊访问判断';
COMMENT ON COLUMN public.reservations.rejected_at IS '卖家拒绝时间';
COMMENT ON COLUMN public.reservations.cancelled_at IS '取消时间';
COMMENT ON COLUMN public.reservations.completed_at IS '卖家确认线下交易完成的时间';
COMMENT ON COLUMN public.reservations.cancel_actor_type IS 'USER用户、ADMIN管理员、SYSTEM联动自动取消';
COMMENT ON COLUMN public.reservations.cancel_actor_id IS '直接取消操作人；SYSTEM时为空，触发管理操作另记审计';
COMMENT ON COLUMN public.reservations.cancel_reason_code IS '设计文档第3.1节取消原因代码';
COMMENT ON COLUMN public.reservations.cancel_reason IS '用户取消原因选填；管理或系统取消必须填写说明';
COMMENT ON COLUMN public.reservations.created_at IS '发起时间';
COMMENT ON COLUMN public.reservations.updated_at IS '最近更新时间，由后端维护';

COMMENT ON TABLE public.chat_messages IS '预约内纯文字消息；发送及历史访问权限由后端校验，终态关闭发送';
COMMENT ON COLUMN public.chat_messages.id IS '递增消息编号，用于历史及增量查询';
COMMENT ON COLUMN public.chat_messages.reservation_id IS '所属预约';
COMMENT ON COLUMN public.chat_messages.sender_id IS '发送者；后端检查为正常交易参与者';
COMMENT ON COLUMN public.chat_messages.client_message_id IS '客户端生成的发送去重UUID，重试必须复用';
COMMENT ON COLUMN public.chat_messages.content IS '1至2000字符原始纯文本，禁止作为HTML解析';
COMMENT ON COLUMN public.chat_messages.created_at IS '发送时间';

COMMENT ON TABLE public.chat_read_cursors IS '每预约每用户的已读位置；参与关系及只前进不后退由后端保证';
COMMENT ON COLUMN public.chat_read_cursors.reservation_id IS '关联预约';
COMMENT ON COLUMN public.chat_read_cursors.user_id IS '读取用户，后端校验为预约参与者';
COMMENT ON COLUMN public.chat_read_cursors.last_read_message_id IS '同预约最后已读消息；NULL表示尚无已读消息';
COMMENT ON COLUMN public.chat_read_cursors.updated_at IS '最近已读位置更新时间';

COMMENT ON TABLE public.reports IS '教材或交易用户举报；提交不改变业务状态，不提供撤回';
COMMENT ON COLUMN public.reports.id IS '举报编号';
COMMENT ON COLUMN public.reports.reporter_id IS '举报人，不向被举报方公开';
COMMENT ON COLUMN public.reports.target_type IS 'LISTING教材，USER交易用户';
COMMENT ON COLUMN public.reports.target_listing_id IS '教材举报对象；用户举报时为空';
COMMENT ON COLUMN public.reports.target_user_id IS '交易用户举报对象；教材举报时为空';
COMMENT ON COLUMN public.reports.reservation_id IS '用户举报必填；教材举报可关联同教材预约';
COMMENT ON COLUMN public.reports.violation_type IS '虚假信息、误导描述、无关内容、恶意交易、违规沟通的枚举代码';
COMMENT ON COLUMN public.reports.reason IS '具体举报原因，不支持另行上传证据';
COMMENT ON COLUMN public.reports.status IS 'PENDING待处理，PROCESSED已处理';
COMMENT ON COLUMN public.reports.result IS 'SUBSTANTIATED违规成立，UNSUBSTANTIATED违规不成立';
COMMENT ON COLUMN public.reports.resolution_note IS '处理说明，已处理时必填';
COMMENT ON COLUMN public.reports.handled_by IS '处理管理员，角色由后端校验';
COMMENT ON COLUMN public.reports.handled_at IS '处理完成时间';
COMMENT ON COLUMN public.reports.created_at IS '举报提交时间';

COMMENT ON TABLE public.ban_records IS '学生封禁及解除历史；解封不恢复原教材、预约或会话';
COMMENT ON COLUMN public.ban_records.id IS '封禁记录编号';
COMMENT ON COLUMN public.ban_records.user_id IS '被封禁学生，角色由后端校验';
COMMENT ON COLUMN public.ban_records.reason IS '封禁原因';
COMMENT ON COLUMN public.ban_records.duration_days IS '1、3、7、30天；NULL表示永久';
COMMENT ON COLUMN public.ban_records.starts_at IS '封禁开始时间';
COMMENT ON COLUMN public.ban_records.ends_at IS '原定到期时间，连续24小时计算；永久封禁为空';
COMMENT ON COLUMN public.ban_records.imposed_by IS '执行封禁的管理员';
COMMENT ON COLUMN public.ban_records.released_at IS '实际解除时间；NULL表示尚未解除';
COMMENT ON COLUMN public.ban_records.release_type IS 'AUTO到期自动解除，MANUAL管理员手动解除';
COMMENT ON COLUMN public.ban_records.released_by IS '手动解除管理员；自动解除为空';
COMMENT ON COLUMN public.ban_records.release_reason IS '手动解除原因；自动解除为空';

COMMENT ON TABLE public.moderation_records IS '追加式管理操作记录；对象存在及查阅举报聊天的权限由后端校验';
COMMENT ON COLUMN public.moderation_records.id IS '管理记录编号';
COMMENT ON COLUMN public.moderation_records.operation_id IS '关联同一次操作的多条记录，不唯一';
COMMENT ON COLUMN public.moderation_records.administrator_id IS '人工操作管理员；系统操作为空';
COMMENT ON COLUMN public.moderation_records.actor_type IS 'ADMIN管理员，SYSTEM系统';
COMMENT ON COLUMN public.moderation_records.action_type IS '下架、取消预约、封禁、解封、自动解封、处理举报或查阅聊天';
COMMENT ON COLUMN public.moderation_records.target_type IS 'LISTING、RESERVATION、USER或REPORT';
COMMENT ON COLUMN public.moderation_records.target_id IS '操作对象编号，多态关联由后端验证';
COMMENT ON COLUMN public.moderation_records.report_id IS '相关举报编号；举报聊天查阅必须填写';
COMMENT ON COLUMN public.moderation_records.reason IS '管理处置原因，按操作类型必填';
COMMENT ON COLUMN public.moderation_records.details IS 'JSON对象形式的变更摘要及必要关联编号，不保存认证秘密';
COMMENT ON COLUMN public.moderation_records.created_at IS '操作发生时间';

COMMENT ON TABLE public.notification_records IS '业务邮件持久化发送任务；外部实际发送在业务事务提交后进行';
COMMENT ON COLUMN public.notification_records.id IS '通知编号';
COMMENT ON COLUMN public.notification_records.event_id IS '稳定业务事件UUID，重试生成任务时不得另换编号';
COMMENT ON COLUMN public.notification_records.recipient_id IS '收件用户';
COMMENT ON COLUMN public.notification_records.recipient_email IS '收件邮箱快照';
COMMENT ON COLUMN public.notification_records.notification_type IS '设计文档第3.2节业务通知类型';
COMMENT ON COLUMN public.notification_records.subject IS '邮件主题';
COMMENT ON COLUMN public.notification_records.body IS '必要的业务通知正文，不保存密码、验证码或会话凭据';
COMMENT ON COLUMN public.notification_records.status IS 'PENDING、SENDING、ACCEPTED、FAILED、UNKNOWN；ACCEPTED不表示送达';
COMMENT ON COLUMN public.notification_records.attempt_count IS '已领取并开始尝试的总次数，最大4次';
COMMENT ON COLUMN public.notification_records.next_attempt_at IS '计划发送或明确失败后的重试时间，无后续计划时为空';
COMMENT ON COLUMN public.notification_records.processing_started_at IS '当前或最后一次任务领取时间，用于超时恢复';
COMMENT ON COLUMN public.notification_records.processing_token IS '本次领取UUID，仅发送中非空；写回时比较令牌以拒绝迟到结果';
COMMENT ON COLUMN public.notification_records.accepted_at IS '外部邮件服务明确接受时间，不表示送达';
COMMENT ON COLUMN public.notification_records.last_attempt_finished_at IS '最后一次处理完成时间';
COMMENT ON COLUMN public.notification_records.provider_message_id IS '外部服务返回的邮件编号，可空';
COMMENT ON COLUMN public.notification_records.last_error_code IS '脱敏错误代码，失败或结果未知时必填';
COMMENT ON COLUMN public.notification_records.created_at IS '事件及任务创建时间';
COMMENT ON COLUMN public.notification_records.updated_at IS '最近处理时间，由后端维护';

COMMENT ON TABLE public.idempotency_records IS '认证业务写操作的成功结果缓存；与业务同事务保存，默认24小时失效';
COMMENT ON COLUMN public.idempotency_records.id IS '幂等记录编号';
COMMENT ON COLUMN public.idempotency_records.user_id IS '已认证调用用户';
COMMENT ON COLUMN public.idempotency_records.request_scope IS '操作及目标范围，如RESERVATION_ACCEPT:123';
COMMENT ON COLUMN public.idempotency_records.request_key IS '客户端幂等键';
COMMENT ON COLUMN public.idempotency_records.request_digest IS '规范化请求参数的64位小写十六进制SHA-256摘要';
COMMENT ON COLUMN public.idempotency_records.resource_type IS '结果对象类型，与编号同时为空或同时非空';
COMMENT ON COLUMN public.idempotency_records.resource_id IS '结果对象编号，多态对象存在由后端校验';
COMMENT ON COLUMN public.idempotency_records.response_status IS '原成功HTTP状态码，200至299';
COMMENT ON COLUMN public.idempotency_records.response_body IS '可安全重放的JSON对象响应，不保存认证秘密';
COMMENT ON COLUMN public.idempotency_records.created_at IS '成功结果提交时间';
COMMENT ON COLUMN public.idempotency_records.expires_at IS '失效时间，由后端默认设置为创建后24小时';

COMMENT ON TABLE public.business_mutex IS '全局业务写互斥记录；业务事务先SELECT FOR UPDATE再校验和更新';
COMMENT ON COLUMN public.business_mutex.id IS '固定为1';
COMMENT ON COLUMN public.business_mutex.name IS '固定为GLOBAL_BUSINESS_WRITE';

-- 唯一的初始业务记录；管理员由后端初始化程序创建，不写入固定账号或密码。
INSERT INTO public.business_mutex (id, name)
VALUES (1, 'GLOBAL_BUSINESS_WRITE');
