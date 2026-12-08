package com.kdt.reservation.chat;

import com.kdt.reservation.accommodation.Accommodation;
import com.kdt.reservation.accommodation.AccommodationRepository;
import com.kdt.reservation.chat.dto.*;
import com.kdt.reservation.common.exception.BusinessException;
import com.kdt.reservation.common.exception.ErrorCode;
import com.kdt.reservation.hostblock.HostBlockService;
import com.kdt.reservation.user.Role;
import com.kdt.reservation.user.UserService;
import com.kdt.reservation.user.Users;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import com.kdt.reservation.chat.realtime.ChatMessageSentEvent;
import org.springframework.context.ApplicationEventPublisher;

import java.util.*;

/**
 * 숙소 문의 채팅
 * - 방의 값(마지막 메시지, 읽음 위치)은 ChatRoomRepository 의 UPDATE 쿼리로만 바꾼다 (갱신 손실 방지)
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ChatService {

    private static final int DEFAULT_MESSAGE_SIZE = 30;
    private static final int MAX_MESSAGE_SIZE = 100;
    private static final int PREVIEW_LENGTH = 50;

    private final ChatRoomRepository chatRoomRepository;
    private final ChatMessageRepository chatMessageRepository;
    private final AccommodationRepository accommodationRepository;
    private final UserService userService;
    private final HostBlockService hostBlockService;
    private final ApplicationEventPublisher eventPublisher;

    // 문의하기: 이 숙소에 내 방이 있으면 그 방, 없으면 새로 (get-or-create)
    // 트랜잭션 없음 (위 설명 참고)
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public OpenChatRoomResponse open(Long userId, OpenChatRoomRequest request) {
        Users guest = userService.findActiveUser(userId);
        Accommodation accommodation = accommodationRepository.findActiveById(request.accommodationId())
                .orElseThrow(() -> new BusinessException(ErrorCode.ACCOMMODATION_NOT_FOUND));

        if (hostBlockService.isBlocked(accommodation.getUser().getId(), userId)) {
            throw new BusinessException(ErrorCode.CHAT_NOT_ALLOWED);
        }

        Optional<ChatRoom> existing = chatRoomRepository.findByAccommodationAndGuest(accommodation.getId(), userId);
        if (existing.isPresent()) {
            return new OpenChatRoomResponse(existing.get().getId(), false);
        }

        try {
            ChatRoom saved = chatRoomRepository.saveAndFlush(ChatRoom.create(accommodation, guest));
            return new OpenChatRoomResponse(saved.getId(), true);
        } catch (DataIntegrityViolationException e) {
            // 거의 같은 순간에 다른 요청이 먼저 만들었다 → 그 방을 돌려준다
            ChatRoom created = chatRoomRepository.findByAccommodationAndGuest(accommodation.getId(), userId)
                    .orElseThrow(() -> e);
            return new OpenChatRoomResponse(created.getId(), false);
        }
    }

    // 내 대화방 목록 (메시지 있는 방만, 최근 대화순)
    public Page<ChatRoomSummaryResponse> getMyRooms(Long userId, Pageable pageable) {
        Users me = userService.findActiveUser(userId);
        Page<ChatRoom> rooms = (me.getRole() == Role.HOST)
                ? chatRoomRepository.findHostRooms(userId, pageable)
                : chatRoomRepository.findGuestRooms(userId, pageable);

        // 방마다 따로 세지 않고 한 번에 (N+1 방지)
        Map<Long, Long> unreadByRoomId = countUnreadByRoom(rooms.getContent(), userId);
        Set<Long> blockingHostIds = findBlockingHostIds(rooms.getContent(), userId);

        return rooms.map(room -> ChatRoomSummaryResponse.of(
                room,
                userId,
                unreadByRoomId.getOrDefault(room.getId(), 0L),
                sendBlockReason(room, userId, blockingHostIds.contains(room.getHost().getId())) == null
        ));
    }

    // 대화방 정보
    public ChatRoomDetailResponse getRoom(Long userId, Long roomId) {
        ChatRoom room = getMyRoom(roomId, userId);
        boolean canSend = sendBlockReason(room, userId, isBlockedInRoom(room, userId)) == null;
        return ChatRoomDetailResponse.of(room, userId, canSend);
    }

    // 메시지 목록 (커서)
    // before: 이 id 보다 이전 / after: 이 id 보다 이후 / 둘 다 없음: 최신. 결과는 항상 오래된 → 최신 순서
    public ChatMessageListResponse getMessages(Long userId, Long roomId, Long before, Long after, Integer size) {
        if (before != null && after != null){
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }

        int pageSize = size == null ? DEFAULT_MESSAGE_SIZE : size;
        if (pageSize < 1 || pageSize > MAX_MESSAGE_SIZE) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }

        ChatRoom chatRoom = getMyRoom(roomId, userId);
        Pageable limit = PageRequest.of(0, pageSize + 1);
        List<ChatMessage> fetched;
        boolean newestFirst;
        if (after != null) {
            fetched = chatMessageRepository.findAfter(chatRoom.getId(), after, limit);
            newestFirst = false;
        } else if (before != null) {
            fetched = chatMessageRepository.findBefore(chatRoom.getId(), before, limit);
            newestFirst = true;
        } else {
            fetched = chatMessageRepository.findLatest(chatRoom.getId(), limit);
            newestFirst = true;
        }
        boolean hasNext = fetched.size() > pageSize;

        List<ChatMessage> page = new ArrayList<>(hasNext ? fetched.subList(0, pageSize) : fetched);
        if (newestFirst) {
            Collections.reverse(page);
        }

        List<ChatMessageResponse> messages = page.stream().map(ChatMessageResponse::of).toList();
        return new ChatMessageListResponse(messages, hasNext);
    }

    // 메시지 보내기
    @Transactional
    public ChatMessageResponse send(Long userId, Long roomId, SendChatMessageRequest request) {
        ChatRoom room = getMyRoom(roomId, userId);

        ErrorCode reason = sendBlockReason(room, userId, isBlockedInRoom(room, userId));
        if (reason != null) {
            throw new BusinessException(reason);
        }

        // 보낸 사람은 방에 이미 있다 (getMyRoom 에서 같이 가져옴). DB 를 또 조회하지 않는다
        Users sender = room.isGuest(userId) ? room.getGuest() : room.getHost();
        String content = request.content().strip();
        ChatMessage saved = chatMessageRepository.save(ChatMessage.create(room, sender, content));

        chatRoomRepository.updateLastMessage(room.getId(), preview(content), saved.getCreated_at());
        // 내가 보낸 메시지는 내가 읽은 것으로 (A3)
        updateLastRead(room, userId, saved.getId());

        ChatMessageResponse response = ChatMessageResponse.of(saved);
        // 실시간 전송은 여기서 하지 않고 "보냈다" 는 사실만 알린다. 커밋된 뒤 ChatMessagePushListener 가 보낸다
        eventPublisher.publishEvent(new ChatMessageSentEvent(
                room.getId(), room.getGuest().getId(), room.getHost().getId(), response));
        return response;
    }

    // 읽음 처리: 지금보다 클 때만 바뀐다 (쿼리가 처리)
    @Transactional
    public void read(Long userId, Long roomId, ReadChatRequest request) {
        ChatRoom room = getMyRoom(roomId, userId);
        Long messageId = request.lastReadMessageId();
        if (!chatMessageRepository.existsInRoom(messageId, roomId)) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }
        updateLastRead(room, userId, messageId);
    }

    // ---------------- 내부 메서드 ----------------

    //방을 찾고, 내가 그 방 참여자인지 확인한다
    private ChatRoom getMyRoom(Long roomId, Long userId) {
        ChatRoom room = chatRoomRepository.findWithMembersById(roomId)
                .orElseThrow(() -> new BusinessException(ErrorCode.CHAT_ROOM_NOT_FOUND));

        if (!room.isGuest(userId) && !room.isHost(userId)) {
            throw new BusinessException(ErrorCode.CHAT_ROOM_ACCESS_DENIED);
        }
        return room;
    }

    // 방 여러 개의 안 읽은 수를 쿼리 한 번으로 → Map<방 id, 안 읽은 수>
    private Map<Long, Long> countUnreadByRoom(List<ChatRoom> rooms, Long userId) {
        if (rooms.isEmpty()) {
            return Map.of();
        }
        List<Long> roomIds = rooms.stream().map(ChatRoom::getId).toList();

        Map<Long, Long> unreadByRoomId = new HashMap<>();
        for (Object[] row : chatMessageRepository.countUnreadByRoomIds(roomIds, userId)) {
            unreadByRoomId.put(((Number) row[0]).longValue(), ((Number) row[1]).longValue());
        }
        return unreadByRoomId;
    }

    // 이 방에서 메시지를 보낼 수 없는 이유. 보낼 수 있으면 null
    // 목록(canSend), 상세(canSend), 보내기(예외) 세 곳이 같은 규칙을 쓰도록 한 곳에 모았다
    private ErrorCode sendBlockReason(ChatRoom room, Long userId, boolean blocked) {
        boolean accommodationDeleted = room.getAccommodation().getDeleted_at() != null;
        boolean counterpartWithdrawn = room.counterpartOf(userId).isDeleted();
        if (accommodationDeleted || counterpartWithdrawn) {
            return ErrorCode.CHAT_ROOM_CLOSED;
        }
        // 차단은 게스트만 막는다. 호스트는 답장 가능
        if (room.isGuest(userId) && blocked) {
            return ErrorCode.CHAT_NOT_ALLOWED;
        }
        return null;
    }

    // 방 하나: 내가 게스트이고 호스트가 나를 차단했나
    private boolean isBlockedInRoom(ChatRoom room, Long userId) {
        return room.isGuest(userId) && hostBlockService.isBlocked(room.getHost().getId(), userId);
    }

    // 방 여러 개: 내가 게스트일 때, 이 방들의 호스트 중 나를 차단한 호스트 id 모음
    private Set<Long> findBlockingHostIds(List<ChatRoom> rooms, Long userId) {
        List<Long> hostIds = rooms.stream()
                .filter(room -> room.isGuest(userId))
                .map(room -> room.getHost().getId())
                .distinct()
                .toList();
        return hostBlockService.findBlockingHostIds(userId, hostIds);
    }

    private void updateLastRead(ChatRoom room, Long userId, Long messageId) {
        if (room.isGuest(userId)) {
            chatRoomRepository.updateGuestLastRead(room.getId(), messageId);
        } else {
            chatRoomRepository.updateHostLastRead(room.getId(), messageId);
        }
    }

    private String preview(String content) {
        return content.length() <= PREVIEW_LENGTH ? content : content.substring(0, PREVIEW_LENGTH);
    }
}