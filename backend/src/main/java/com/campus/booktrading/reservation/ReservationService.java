package com.campus.booktrading.reservation;

import static com.campus.booktrading.common.response.ErrorCode.*;

import com.campus.booktrading.auth.model.CurrentUser;
import com.campus.booktrading.auth.service.SessionService;
import com.campus.booktrading.common.exception.BusinessException;
import com.campus.booktrading.reservation.ReservationMapper.Reservation;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ReservationService {
    private final ReservationMapper mapper;
    private final SessionService sessions;
    private final ReservationNotifications notifications;

    public ReservationService(ReservationMapper mapper, SessionService sessions,
                              ReservationNotifications notifications) {
        this.mapper = mapper;
        this.sessions = sessions;
        this.notifications = notifications;
    }

    private long writer(String token) {
        sessions.lockBusinessWrites();
        CurrentUser user = sessions.authenticate(token);
        if (user == null) throw new BusinessException(UNAUTHENTICATED);
        if (!"NORMAL".equals(user.status())) throw new BusinessException(ACCOUNT_BANNED);
        return user.id();
    }

    public Reservation create(long listingId, String token) {
        long buyer = writer(token);
        if (listingId < 1) throw new BusinessException(VALIDATION_ERROR);
        var listing = mapper.lockListing(listingId);
        if (listing == null) throw new BusinessException(RESOURCE_NOT_FOUND);
        if (buyer == listing.sellerId()) throw new BusinessException(ACCESS_DENIED, "不能预约自己的教材");
        if (!"ON_SALE".equals(listing.status()) || !"NORMAL".equals(listing.sellerStatus()))
            throw new BusinessException(STATE_CONFLICT, "教材已停止出售或卖家账号不可用");
        Long id = mapper.create(listingId, buyer, listing.sellerId());
        if (id == null) throw new BusinessException(STATE_CONFLICT, "你已有该教材的有效预约");
        notifications.enqueue(id, "RESERVATION_CREATED", "收到新的预约申请");
        return detail(id, buyer);
    }

    public record Page(List<Reservation> items, long total, int page, int size) {}

    @Transactional(readOnly = true)
    public Page list(long userId, String role, String status, int page, int size) {
        if (!List.of("BUYER","SELLER").contains(role) || page < 1 || page > 1000000 || size < 1 || size > 100
                || (status != null && !List.of("PENDING","CANCELLED","REJECTED","CONFIRMED","COMPLETED").contains(status)))
            throw new BusinessException(VALIDATION_ERROR, "请检查预约身份、状态或分页参数");
        boolean buying = "BUYER".equals(role);
        return new Page(mapper.list(userId, buying, status, size, (page - 1) * size),
                        mapper.count(userId, buying, status), page, size);
    }

    @Transactional(readOnly = true)
    public Reservation detail(long id, long userId) {
        if (id < 1) throw new BusinessException(VALIDATION_ERROR);
        var row = mapper.detail(id, userId);
        if (row == null) throw new BusinessException(RESOURCE_NOT_FOUND);
        return row;
    }

    public enum Action { CANCEL, REJECT }

    public Reservation respond(long id, String token, Action action) {
        long userId = writer(token);
        var row = detail(id, userId);
        boolean reject = action == Action.REJECT;
        if (userId != (reject ? row.sellerId() : row.buyerId()))
            throw new BusinessException(ACCESS_DENIED, reject ? "仅卖家可拒绝预约" : "仅买家可取消待确认预约");
        int changed = reject ? mapper.reject(id, userId) : mapper.cancel(id, userId);
        if (changed != 1) throw new BusinessException(STATE_CONFLICT, "预约已不处于待确认状态");
        if (reject) notifications.enqueue(id, "RESERVATION_REJECTED", "卖家已拒绝预约");
        else notifications.enqueue(id, "RESERVATION_CANCELLED", "预约已取消");
        return detail(id, userId);
    }

    /** 教材模块持有业务锁并更新教材状态后，在同一事务内调用。 */
    @Transactional(propagation = Propagation.MANDATORY)
    public int cancelPendingForListing(long listingId) {
        var listing = mapper.lockListing(listingId);
        if (listing == null) throw new BusinessException(RESOURCE_NOT_FOUND);
        if ("WITHDRAWN".equals(listing.status()) && !"SELF".equals(listing.withdrawalType()))
            throw new BusinessException(STATE_CONFLICT, "仅支持卖家主动下架");
        var ids = switch (listing.status()) {
            case "WITHDRAWN" -> mapper.cancelPending(listingId, "LISTING_SELF_WITHDRAWN", "卖家已下架教材");
            case "SOLD" -> mapper.cancelPending(listingId, "LISTING_SELF_SOLD", "卖家已自行售出教材");
            default -> throw new BusinessException(STATE_CONFLICT, "教材尚未下架或售出");
        };
        for (long id : ids) notifications.enqueue(id, "RESERVATION_CANCELLED", "预约已自动取消");
        return ids.size();
    }
}
