package com.kdt.reservation.common.delayedjob;

//역할 ) type()과 handle(Long targetId). 새 작업 = enum값 하나 + 이 인터페이스 구현 클래스 하나
public interface DelayedJobHandler {

    //어떤 JobTYPE을 처리하는 핸들러인지
    public JobType type();
    //대상 ID(EX: 예약번호)를 받아 실제 일을 한다
    public void handle(Long targetId);

}
