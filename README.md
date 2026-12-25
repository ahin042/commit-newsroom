# commit-news

IntelliJ 기반 IDE의 상태바에 커밋 상태를 뉴스 자막처럼 보여주는 플러그인입니다.

- 지원: 2025.3 이상의 IntelliJ 기반 IDE (Git 플러그인 필요)
- 파일과 Git 상태는 읽기만 하고 바꾸지 않습니다.

## 쓰는 법

- 자막에 마우스를 올리면 멈추고 전체 제목이 보입니다. 클릭하면 커밋 창이 열립니다.
- 자막을 우클릭하면 다음 뉴스, 오늘 방송 종료, 설정을 고를 수 있습니다.
- 설정은 `Settings > Tools > Commit Newsroom`에 있습니다. 끈 자막도 여기서 다시 켭니다.

## 개발

JDK 21이 필요합니다.

| 명령 | 하는 일 |
|---|---|
| `./gradlew build` | 빌드와 테스트 |
| `./gradlew runIde` | 플러그인이 설치된 IDE 실행 |
| `./gradlew verifyPlugin` | 여러 IDE와의 호환성 검사 |

## 이름 바꾸기

`gradle.properties`의 `pluginName`만 바꾸면 플러그인 이름과 화면 글자에 함께 반영됩니다.
