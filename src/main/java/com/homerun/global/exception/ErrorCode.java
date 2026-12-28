package com.homerun.global.exception;

import org.springframework.http.HttpStatus;

/** 도메인마다 이 인터페이스를 구현한 enum을 만든다. enum 상수 이름이 응답의 code가 된다. */
public interface ErrorCode {

    String name();

    HttpStatus getStatus();

    String getMessage();
}
