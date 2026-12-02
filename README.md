# Calendar Wallpaper

구글 캘린더 일정이 갤럭시 홈 화면 배경에 자동으로 뜨는 안드로이드 앱.
매일 보는 폰 배경에서 일정을 바로 확인하고 싶어서 만들었다.

<p>
  <img src="docs/images/01_wallpaper.png" width="200" />
  <img src="docs/images/02_events.png" width="200" />
  <img src="docs/images/03_todo.png" width="200" />
  <img src="docs/images/04_widget.png" width="200" />
</p>

## 주요 기능

- 홈 화면 배경화면 — 월간 달력과 오늘 일정을 그린 이미지를 자동 적용
- 자동 갱신 — 캘린더 변경, 자정, 일정 종료 시점에 앱을 열지 않아도 반영
- 일정 관리 — 추가, 수정, 삭제, 색 지정. 구글 캘린더와 양방향 반영
- 할 일 — 체크, 진행률, 달력에 날짜별 완료율 표시
- 할 일 위젯 — 크기 조절, 날짜 이동, 홈 화면에서 바로 체크와 추가

## 기술 스택

Kotlin, Jetpack Compose, Room, Calendar Provider, WorkManager, AlarmManager, App Widget

## 설계에서 고민한 것

- 구글·삼성 API 대신 Calendar Provider — 로그인과 서버 없이 폰에 동기화된 캘린더를 바로 읽고 씀
- 이벤트 기반 갱신 — 상시 실행 대신 시스템 예약으로만 깨움. 평소 앱 프로세스 0개
- 표시 기준을 앱 설정으로 — 삼성 캘린더 앱의 표시 설정에 끌려다니던 구조를 변경
- 할 일은 앱 자체 DB(Room) — 캘린더에 저장하는 방식을 시험해 본 뒤 기존 일정과 섞이는 문제로 전환
- 디자인 토큰 — 글자 크기 3단계, 회색 3단계, 8dp 간격으로 화면 규칙 통일

## 작업 방식

기획과 설계, 검증은 직접 하고 구현은 Claude Code로 진행했다.
결과를 보고 고치는 방식이 반복돼서, 디자인 규칙과 예외 상태를 먼저 정하고
요구사항을 번호로 전달한 뒤 항목별 완료 보고로 검증하는 순서로 바꿨다.
작업 규칙은 [CLAUDE.md](CLAUDE.md)에 있다.

## 개인정보

캘린더와 할 일 데이터는 기기 안에서만 처리하고, 외부 서버로 보내지 않는다.

## 빌드

Android Studio에서 열거나 아래 명령으로 빌드한다. Android 12 이상 기기에서 테스트했다.

    ./gradlew assembleDebug

## 남은 과제

- 흰색 테마
- 할 일 전용 달력 화면 (날짜별 달성률)
- 위젯 목록 스크롤
