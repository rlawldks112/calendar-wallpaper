<h1 align="center">Calendar Wallpaper</h1>

<p align="center">구글 캘린더 일정을 홈 화면 배경화면에 그려주는 Android 앱</p>

<p align="center">
  <img src="docs/images/01_events.png" width="200">
  <img src="docs/images/02_todo.png" width="200">
  <img src="docs/images/03_wallpaper.png" width="200">
  <img src="docs/images/04_widget.png" width="200">
</p>

매일 보는 홈 화면에서 오늘 일정을 바로 확인하고 싶어서 만들었다. 2026년 11–12월, 1인 개인 프로젝트.

## 주요 기능

**배경화면**
- 이번 달 달력 + 오늘 일정 자동 표시
- 다음 일정 강조

**일정**
- 추가·수정·삭제, 색 지정
- 구글 캘린더와 양방향 반영

**할 일**
- 날짜별 체크
- 달력에 완료율 링·막대 표시
- 스와이프 삭제와 실행 취소

**위젯**
- 크기에 따라 바뀌는 레이아웃
- 홈 화면에서 바로 체크·추가

## 기술 스택

minSdk 29 / targetSdk 35 · Kotlin

#### 화면
- [Jetpack Compose](https://developer.android.com/compose) — 앱 UI 전체
- [Material3](https://m3.material.io/) — 컴포넌트 및 테마

#### 데이터
- [CalendarProvider (CalendarContract)](https://developer.android.com/guide/topics/providers/calendar-provider) — 기기 내 캘린더 읽기·쓰기
- [Room](https://developer.android.com/training/data-storage/room) — 할 일 로컬 저장

#### 백그라운드 갱신
- [WorkManager](https://developer.android.com/topic/libraries/architecture/workmanager) — 캘린더 변경 감지 및 갱신 작업 스케줄링
- [AlarmManager](https://developer.android.com/reference/android/app/AlarmManager) — 자정·일정 종료 시각 정확한 트리거
- [WallpaperManager](https://developer.android.com/reference/android/app/WallpaperManager) — 렌더링된 Bitmap을 배경화면으로 적용
- [Canvas API](https://developer.android.com/reference/android/graphics/Canvas) — 배경화면용 달력 직접 렌더링

#### 위젯
- [AppWidget (RemoteViews)](https://developer.android.com/develop/ui/views/appwidgets) — API 31+는 `SizeF` 맵으로 크기별 레이아웃 자동 선택, API 29–30은 위젯 옵션의 width/height를 직접 읽어 레이아웃 결정

## 구조

```mermaid
flowchart TD
    CP[CalendarProvider]
    DB[(Room DB)]

    CP --> CalRepo[CalendarRepository]
    DB --> TodoRepo[TodoRepository]

    CalRepo --> VM[MainViewModel<br/>앱 화면]
    TodoRepo --> VM

    CalRepo --> Worker[WallpaperUpdateWorker]
    Worker --> Renderer[WallpaperRenderer<br/>Canvas]
    Renderer --> WM[WallpaperManager<br/>배경화면 적용]

    CalRepo --> Widget[TodoWidgetProvider<br/>위젯]
    TodoRepo --> Widget

    AlarmMgr[AlarmManager<br/>자정·일정 종료] --> Worker
    WorkMgr[WorkManager<br/>캘린더 변경 감지] --> Worker
    BootRecv[BootReceiver<br/>부팅·시간 변경] --> Worker
```

## 설계 결정

### CalendarProvider 사용
- 대신: 구글 Calendar API, 삼성 전용 API
- 이유: 로그인·서버 없이 기기에 동기화된 캘린더를 바로 읽고 씀

### 이벤트 기반 갱신
- 이유: 앱을 열지 않아도 배경화면이 항상 최신 일정을 반영해야 함
- 결과: 캘린더 변경(WorkManager), 자정·일정 종료(AlarmManager), 부팅·시간 변경(BootReceiver)마다 갱신. 평소 앱 프로세스 없음

### 단색 배경 채택
- 대신: 기존 배경화면 위에 달력을 그리는 방식
- 이유: 배경 이미지 읽기 권한·원본 보관·변경 감지가 필요해 불안정했음

### 할 일은 Room으로
- 대신: CalendarProvider에 일정으로 저장
- 이유: 기존 일정과 섞이고 완료 상태를 표현하기 어려웠음

### 디자인 토큰 먼저 정의
- 이유: 구현 후 결과를 보고 고치는 방식이 반복됨
- 결과: 글자 크기·회색·간격 기준을 토큰으로 먼저 정의한 뒤 구현. 디자인을 처음부터 다시 하는 일이 없어짐

## 문제 해결 사례

<details>
<summary>캘린더를 수정해도 배경에 반영되지 않는 문제</summary>

- 증상: 일정을 추가·수정해도 배경화면은 앱을 직접 열어야만 바뀌었다
- 원인: WorkManager의 캘린더 변경 감지 트리거(content URI 트리거)가 일회용인데, 실행 후 다시 등록하지 않았다
- 해결: 앱 실행 후·부팅 후·앱 업데이트 후 모두 재등록하고, 삼성 기기의 배터리 최적화에 대응하는 처리를 추가했다

</details>

<details>
<summary>저장했는데 앱에도 삼성 캘린더 앱에도 안 보이는 문제</summary>

- 증상: 저장 성공 로그가 찍히는데 앱에도 삼성 캘린더 앱에도 일정이 보이지 않았다
- 원인: logcat과 adb로 CalendarContract DB를 직접 조회하니 삼성 계정의 숨김 캘린더에 저장되고 있었다
- 해결: 표시 기준을 삼성 캘린더 앱의 `visible` 컬럼 대신 앱 자체 설정으로 옮겼다. 기존 일정이 실제로 구글 캘린더에 있다는 걸 확인하고 기본 저장 캘린더로 지정했다

</details>

<details>
<summary>위젯 크기별 레이아웃 깨짐</summary>

- 증상: 큰 크기로 늘리면 "위젯을 추가할 수 없습니다" 오류가 떴다
- 원인: RemoteViews가 지원하지 않는 `View` 태그를 레이아웃에 사용했다
- 해결: 대표 크기별로 캡처해서 확인하는 방식으로 디버깅했고, 지원하는 위젯으로 교체하고 너비·높이 구간별로 레이아웃을 나눴다. 좁은 폭에서 머리 줄이 잘리던 문제를 수정하고, 터치 영역에 48dp 기준을 적용했다

</details>

## 작업 방식

요구사항에 번호 부여 → 계획 보고 → 승인 → 구현 → 항목별 완료 표 순서로 진행했다. Claude Code가 완료라고 보고했지만 실제로는 빠진 작업이 있었던 경험 때문에 이 규칙을 `CLAUDE.md`로 저장했다.

## 개인정보

앱이 읽는 데이터는 기기 내 캘린더(CalendarProvider)와 앱 자체 할 일 DB뿐이다. `AndroidManifest.xml`에 INTERNET 권한이 없어 어떤 데이터도 외부로 전송되지 않는다.

## 빌드 방법

```bash
git clone https://github.com/rlawldks112/calendar-wallpaper.git
cd calendar-wallpaper
./gradlew assembleDebug
adb install app/build/outputs/apk/debug/app-debug.apk
```

- Android Studio Ladybug 이상 권장
- 갤럭시 S24, Android 15 실기기에서 테스트
- 배경화면 적용 권한, 캘린더 읽기/쓰기 권한이 필요하다

## 남은 과제

- 흰색 테마
- 할 일 전용 달력 화면 (날짜별 달성률 뷰)
- 위젯 목록 스크롤
