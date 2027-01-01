package com.gyunnybot.shellwrap_server.analysis.stats;

/**
 * 카드 계산기 공통 인터페이스.
 * 표시 조건을 만족하지 못하면 null을 반환한다.
 *
 * @param <T> 카드 데이터 타입
 */
public interface CardCalculator<T> {

    /**
     * 카드 데이터를 계산한다.
     *
     * @param context 계산에 필요한 컨텍스트
     * @return 카드 데이터, 표시 조건 미충족 시 null
     */
    T calculate(CardContext context);
}
