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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;
import com.kdt.reservation.chat.realtime.ChatMessageSentEvent;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ChatServiceTest {

    private static final Long GUEST_ID = 5L;
    private static final Long HOST_ID = 35L;
    private static final Long OTHER_ID = 99L;
    private static final Long ROOM_ID = 10L;
    private static final Long ACCOMMODATION_ID = 185L;

    @Mock
    private ChatRoomRepository chatRoomRepository;
    @Mock
    private ChatMessageRepository chatMessageRepository;
    @Mock
    private AccommodationRepository accommodationRepository;
    @Mock
    private UserService userService;
    @Mock
    private HostBlockService hostBlockService;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private ChatService chatService;

    private Users guest;
    private Users host;
    private Accommodation accommodation;
    private ChatRoom room;

    @BeforeEach
    void setUp() {
        guest = user(GUEST_ID, Role.GUEST);
        host = user(HOST_ID, Role.HOST);

        accommodation = new Accommodation();
        accommodation.setId(ACCOMMODATION_ID);
        accommodation.setName("채팅 테스트 펜션");
        accommodation.setUser(host);

        room = ChatRoom.create(accommodation, guest);
        ReflectionTestUtils.setField(room, "id", ROOM_ID);
    }

    // 엔티티 id 는 DB 가 매기는 값이라, 테스트에서는 강제로 넣는다
    private Users user(Long id, Role role) {
        Users user = Users.createLocal("user" + id, "encoded", "이름", "닉네임" + id,
                "010000000" + id, LocalDate.of(1998, 5, 17), role);
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }

    private ChatMessage message(Long id, Users sender) {
        ChatMessage message = ChatMessage.create(room, sender, "메시지" + id);
        ReflectionTestUtils.setField(message, "id", id);
        return message;
    }

    private List<Long> idsOf(ChatMessageListResponse response) {
        return response.messages().stream().map(ChatMessageResponse::messageId).toList();
    }

    // ================= 14.1 문의하기 =================

    @Test
    @DisplayName("문의하기: 방이 없으면 새로 만들고 created=true")
    void open_newRoom() {
        given(userService.findActiveUser(GUEST_ID)).willReturn(guest);
        given(accommodationRepository.findActiveById(ACCOMMODATION_ID)).willReturn(Optional.of(accommodation));
        given(chatRoomRepository.findByAccommodationAndGuest(ACCOMMODATION_ID, GUEST_ID)).willReturn(Optional.empty());
        given(chatRoomRepository.saveAndFlush(any(ChatRoom.class))).willReturn(room);

        OpenChatRoomResponse response = chatService.open(GUEST_ID, new OpenChatRoomRequest(ACCOMMODATION_ID));

        assertThat(response.roomId()).isEqualTo(ROOM_ID);
        assertThat(response.created()).isTrue();
    }

    @Test
    @DisplayName("문의하기: 이미 방이 있으면 그 방을 돌려주고 저장하지 않는다 (get-or-create)")
    void open_existingRoom() {
        given(userService.findActiveUser(GUEST_ID)).willReturn(guest);
        given(accommodationRepository.findActiveById(ACCOMMODATION_ID)).willReturn(Optional.of(accommodation));
        given(chatRoomRepository.findByAccommodationAndGuest(ACCOMMODATION_ID, GUEST_ID)).willReturn(Optional.of(room));

        OpenChatRoomResponse response = chatService.open(GUEST_ID, new OpenChatRoomRequest(ACCOMMODATION_ID));

        assertThat(response.created()).isFalse();
        verify(chatRoomRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("문의하기: 동시에 다른 요청이 먼저 만들어 UNIQUE 에러가 나면, 그 방을 다시 찾아 돌려준다")
    void open_concurrentDuplicate() {
        given(userService.findActiveUser(GUEST_ID)).willReturn(guest);
        given(accommodationRepository.findActiveById(ACCOMMODATION_ID)).willReturn(Optional.of(accommodation));
        // 첫 번째 조회: 없음 / 저장 실패 후 두 번째 조회: 있음
        given(chatRoomRepository.findByAccommodationAndGuest(ACCOMMODATION_ID, GUEST_ID))
                .willReturn(Optional.empty(), Optional.of(room));
        given(chatRoomRepository.saveAndFlush(any(ChatRoom.class)))
                .willThrow(new DataIntegrityViolationException("uk_chat_room"));

        OpenChatRoomResponse response = chatService.open(GUEST_ID, new OpenChatRoomRequest(ACCOMMODATION_ID));

        assertThat(response.roomId()).isEqualTo(ROOM_ID);
        assertThat(response.created()).isFalse();
    }

    @Test
    @DisplayName("문의하기: 호스트가 나를 차단했으면 403 CHAT_NOT_ALLOWED")
    void open_blocked() {
        given(userService.findActiveUser(GUEST_ID)).willReturn(guest);
        given(accommodationRepository.findActiveById(ACCOMMODATION_ID)).willReturn(Optional.of(accommodation));
        given(hostBlockService.isBlocked(HOST_ID, GUEST_ID)).willReturn(true);

        assertThatThrownBy(() -> chatService.open(GUEST_ID, new OpenChatRoomRequest(ACCOMMODATION_ID)))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.CHAT_NOT_ALLOWED);
    }

    @Test
    @DisplayName("문의하기: 없거나 삭제된 숙소면 404")
    void open_accommodationNotFound() {
        given(userService.findActiveUser(GUEST_ID)).willReturn(guest);
        given(accommodationRepository.findActiveById(ACCOMMODATION_ID)).willReturn(Optional.empty());

        assertThatThrownBy(() -> chatService.open(GUEST_ID, new OpenChatRoomRequest(ACCOMMODATION_ID)))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.ACCOMMODATION_NOT_FOUND);
    }

    // ================= 14.2 방 목록 =================

    @Test
    @DisplayName("방 목록(호스트): 호스트 쿼리를 쓰고, 안 읽은 수와 상대(게스트)를 채운다")
    void getMyRooms_host() {
        Pageable pageable = PageRequest.of(0, 20);
        given(userService.findActiveUser(HOST_ID)).willReturn(host);
        given(chatRoomRepository.findHostRooms(HOST_ID, pageable)).willReturn(new PageImpl<>(List.of(room), pageable, 1));
        given(chatMessageRepository.countUnreadByRoomIds(List.of(ROOM_ID), HOST_ID))
                .willReturn(List.<Object[]>of(new Object[]{ROOM_ID, 3L}));

        Page<ChatRoomSummaryResponse> result = chatService.getMyRooms(HOST_ID, pageable);

        ChatRoomSummaryResponse summary = result.getContent().get(0);
        assertThat(summary.unreadCount()).isEqualTo(3L);
        assertThat(summary.counterpart().userId()).isEqualTo(GUEST_ID);
        assertThat(summary.canSend()).isTrue();
        verify(chatRoomRepository, never()).findGuestRooms(anyLong(), any());
    }

    @Test
    @DisplayName("방 목록: 방이 하나도 없으면 안 읽은 수 쿼리를 부르지 않는다 (in () 빈 목록 SQL 에러 방지)")
    void getMyRooms_empty() {
        Pageable pageable = PageRequest.of(0, 20);
        given(userService.findActiveUser(GUEST_ID)).willReturn(guest);
        given(chatRoomRepository.findGuestRooms(GUEST_ID, pageable)).willReturn(Page.empty(pageable));

        Page<ChatRoomSummaryResponse> result = chatService.getMyRooms(GUEST_ID, pageable);

        assertThat(result.getContent()).isEmpty();
        verify(chatMessageRepository, never()).countUnreadByRoomIds(any(), any());
    }

    // ================= ① 참여자 확인 =================

    @Test
    @DisplayName("방 정보: 없는 방이면 404")
    void getRoom_notFound() {
        given(chatRoomRepository.findWithMembersById(ROOM_ID)).willReturn(Optional.empty());

        assertThatThrownBy(() -> chatService.getRoom(GUEST_ID, ROOM_ID))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.CHAT_ROOM_NOT_FOUND);
    }

    @Test
    @DisplayName("방 정보: 게스트도 호스트도 아니면 403")
    void getRoom_notParticipant() {
        given(chatRoomRepository.findWithMembersById(ROOM_ID)).willReturn(Optional.of(room));

        assertThatThrownBy(() -> chatService.getRoom(OTHER_ID, ROOM_ID))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.CHAT_ROOM_ACCESS_DENIED);
    }

    // ================= ③ 메시지 목록 (커서) =================

    @Test
    @DisplayName("메시지(최신): size+1 개를 요청하고, 넘치면 hasNext=true, 1개 버리고 오래된순으로 뒤집는다")
    void getMessages_latest() {
        given(chatRoomRepository.findWithMembersById(ROOM_ID)).willReturn(Optional.of(room));
        // DB 는 최신순으로 3개(size 2 + 1)를 준다
        given(chatMessageRepository.findLatest(ROOM_ID, PageRequest.of(0, 3)))
                .willReturn(List.of(message(5L, host), message(4L, host), message(3L, guest)));

        ChatMessageListResponse response = chatService.getMessages(GUEST_ID, ROOM_ID, null, null, 2);

        assertThat(idsOf(response)).containsExactly(4L, 5L);
        assertThat(response.hasNext()).isTrue();
    }

    @Test
    @DisplayName("메시지(before): 남은 게 size 보다 적으면 hasNext=false")
    void getMessages_before_lastPage() {
        given(chatRoomRepository.findWithMembersById(ROOM_ID)).willReturn(Optional.of(room));
        given(chatMessageRepository.findBefore(ROOM_ID, 2L, PageRequest.of(0, 3)))
                .willReturn(List.of(message(1L, guest)));

        ChatMessageListResponse response = chatService.getMessages(GUEST_ID, ROOM_ID, 2L, null, 2);

        assertThat(idsOf(response)).containsExactly(1L);
        assertThat(response.hasNext()).isFalse();
    }

    @Test
    @DisplayName("메시지(after): 이미 오래된순이라 뒤집지 않는다")
    void getMessages_after() {
        given(chatRoomRepository.findWithMembersById(ROOM_ID)).willReturn(Optional.of(room));
        given(chatMessageRepository.findAfter(ROOM_ID, 5L, PageRequest.of(0, 31)))
                .willReturn(List.of(message(6L, host), message(7L, host)));

        ChatMessageListResponse response = chatService.getMessages(GUEST_ID, ROOM_ID, null, 5L, null);

        assertThat(idsOf(response)).containsExactly(6L, 7L);
        assertThat(response.hasNext()).isFalse();
    }

    @Test
    @DisplayName("메시지: before 와 after 를 같이 보내면 400 이고 DB 를 보지 않는다")
    void getMessages_beforeAndAfter() {
        assertThatThrownBy(() -> chatService.getMessages(GUEST_ID, ROOM_ID, 5L, 1L, null))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_INPUT);
        verify(chatRoomRepository, never()).findWithMembersById(any());
    }

    @Test
    @DisplayName("메시지: size 가 1~100 밖이면 400")
    void getMessages_invalidSize() {
        assertThatThrownBy(() -> chatService.getMessages(GUEST_ID, ROOM_ID, null, null, 0))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_INPUT);
        assertThatThrownBy(() -> chatService.getMessages(GUEST_ID, ROOM_ID, null, null, 101))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_INPUT);
    }

    // ================= 14.5 보내기 =================

    @Test
    @DisplayName("보내기(게스트): 앞뒤 공백을 지워 저장하고, 방 마지막 메시지와 내 읽음 위치를 바꾼다")
    void send_guest() {
        LocalDateTime sentAt = LocalDateTime.of(2026, 12, 3, 15, 0);
        given(chatRoomRepository.findWithMembersById(ROOM_ID)).willReturn(Optional.of(room));
        // 저장하면 DB 가 id 와 시각을 채워 준 것처럼 만든다
        given(chatMessageRepository.save(any(ChatMessage.class))).willAnswer(invocation -> {
            ChatMessage saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 120L);
            ReflectionTestUtils.setField(saved, "created_at", sentAt);
            return saved;
        });

        ChatMessageResponse response = chatService.send(GUEST_ID, ROOM_ID, new SendChatMessageRequest("  주차 가능한가요?  "));

        assertThat(response.content()).isEqualTo("주차 가능한가요?");
        verify(chatRoomRepository).updateLastMessage(ROOM_ID, "주차 가능한가요?", sentAt);
        verify(chatRoomRepository).updateGuestLastRead(ROOM_ID, 120L);

        // 실시간 전송용 이벤트: 받을 두 사람과 메시지를 담아 발행
        ArgumentCaptor<ChatMessageSentEvent> captor = ArgumentCaptor.forClass(ChatMessageSentEvent.class);
        verify(eventPublisher).publishEvent(captor.capture());
        assertThat(captor.getValue().roomId()).isEqualTo(ROOM_ID);
        assertThat(captor.getValue().guestId()).isEqualTo(GUEST_ID);
        assertThat(captor.getValue().hostId()).isEqualTo(HOST_ID);
        assertThat(captor.getValue().message().messageId()).isEqualTo(120L);
    }

    @Test
    @DisplayName("보내기(호스트): 호스트 읽음 위치를 바꾸고, 차단 여부는 보지 않는다")
    void send_host() {
        given(chatRoomRepository.findWithMembersById(ROOM_ID)).willReturn(Optional.of(room));
        given(chatMessageRepository.save(any(ChatMessage.class))).willAnswer(invocation -> {
            ChatMessage saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 121L);
            return saved;
        });

        chatService.send(HOST_ID, ROOM_ID, new SendChatMessageRequest("네 가능합니다"));

        verify(chatRoomRepository).updateHostLastRead(ROOM_ID, 121L);
        verify(hostBlockService, never()).isBlocked(anyLong(), anyLong());
    }

    @Test
    @DisplayName("보내기: 호스트에게 차단된 게스트면 403 이고 저장하지 않는다")
    void send_blockedGuest() {
        given(chatRoomRepository.findWithMembersById(ROOM_ID)).willReturn(Optional.of(room));
        given(hostBlockService.isBlocked(HOST_ID, GUEST_ID)).willReturn(true);

        assertThatThrownBy(() -> chatService.send(GUEST_ID, ROOM_ID, new SendChatMessageRequest("안녕하세요")))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.CHAT_NOT_ALLOWED);
        verify(chatMessageRepository, never()).save(any());
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    @DisplayName("보내기: 숙소가 삭제됐으면 409 CHAT_ROOM_CLOSED")
    void send_accommodationDeleted() {
        accommodation.setDeleted_at(LocalDateTime.now());
        given(chatRoomRepository.findWithMembersById(ROOM_ID)).willReturn(Optional.of(room));

        assertThatThrownBy(() -> chatService.send(GUEST_ID, ROOM_ID, new SendChatMessageRequest("안녕하세요")))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.CHAT_ROOM_CLOSED);
    }

    @Test
    @DisplayName("보내기: 상대가 탈퇴했으면 409 CHAT_ROOM_CLOSED")
    void send_counterpartWithdrawn() {
        host.withdraw();
        given(chatRoomRepository.findWithMembersById(ROOM_ID)).willReturn(Optional.of(room));

        assertThatThrownBy(() -> chatService.send(GUEST_ID, ROOM_ID, new SendChatMessageRequest("안녕하세요")))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.CHAT_ROOM_CLOSED);
    }

    // ================= 14.6 읽음 =================

    @Test
    @DisplayName("읽음: 이 방의 메시지면 내 읽음 위치를 바꾼다")
    void read_success() {
        given(chatRoomRepository.findWithMembersById(ROOM_ID)).willReturn(Optional.of(room));
        given(chatMessageRepository.existsInRoom(120L, ROOM_ID)).willReturn(true);

        chatService.read(GUEST_ID, ROOM_ID, new ReadChatRequest(120L));

        verify(chatRoomRepository).updateGuestLastRead(ROOM_ID, 120L);
    }

    @Test
    @DisplayName("읽음: 이 방의 메시지가 아니면 400")
    void read_messageNotInRoom() {
        given(chatRoomRepository.findWithMembersById(ROOM_ID)).willReturn(Optional.of(room));
        given(chatMessageRepository.existsInRoom(999L, ROOM_ID)).willReturn(false);

        assertThatThrownBy(() -> chatService.read(GUEST_ID, ROOM_ID, new ReadChatRequest(999L)))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_INPUT);
        verify(chatRoomRepository, never()).updateGuestLastRead(any(), any());
    }
}