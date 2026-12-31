# Commit Newsroom

[English](README.md) | 한국어

커밋을 미루면 상태바에서 속보가 나옵니다.

![상태바 뉴스 자막](docs/ticker-ko.gif)

IntelliJ 기반 IDE의 상태바에 커밋 상태를 뉴스 자막처럼 보여주는 플러그인입니다. 커밋 안 한 줄 수, 변경이 생긴 뒤 지난 시간, 푸시 안 한 커밋 수를 뉴스 제목으로 알려줍니다.

- 2025.3 이상의 IntelliJ 기반 IDE에서 동작합니다. Git 플러그인이 켜져 있어야 합니다.
- 파일과 Git 상태는 읽기만 하고 바꾸지 않습니다.
- 한국어와 영어를 지원합니다.

## 단계

줄 수와 시간 중 하나라도 기준에 닿으면 그 단계가 되고, 심해질수록 뉴스도 다급해집니다.

| 단계 | 줄 수 | 지난 시간 | 뉴스 예 |
|---|---|---|---|
| 평온 | | | `[단신]` 커밋 당국 "현재까지 특이사항 없음" |
| 주의 | 100줄 | 1시간 | `[속보]` 미커밋 120줄 발생... 당국 "아직은 괜찮아" |
| 경고 | 300줄 | 3시간 | `[날씨]` 미커밋 340줄 먹구름 북상, 커밋 우산 챙겨야 |
| 재난 | 500줄 | 6시간 | `[재난문자]` 미커밋 620줄 접근 중, 즉시 커밋 바랍니다 |

- 줄 수는 추가한 줄과 삭제한 줄의 합입니다. 새 파일은 포함하고 바이너리 파일은 뺍니다.
- Git이 아직 추적하지 않는 새 파일은 저장소마다 앞의 1,000개까지, 파일마다 앞의 1MB까지만 셉니다.
- 시간은 변경이 처음 생긴 때부터 셉니다. IDE를 껐다 켜도 이어지고, 변경이 모두 사라지면 처음부터 다시 셉니다.
- 단계가 바뀌거나 커밋, 푸시를 하면 바로 속보가 끼어듭니다.
- 저장소가 여러 개면 줄 수와 커밋 수를 합치고, 시간은 가장 오래된 변경을 기준으로 합니다.

## 설치

1. IDE에서 `Settings > Plugins`를 열고 `Marketplace` 탭을 고릅니다.
2. `Commit Newsroom`을 검색해 `Install`을 누릅니다.

[JetBrains Marketplace 페이지](https://plugins.jetbrains.com/plugin/37763-commit-newsroom)에서도 설치할 수 있습니다.

### 직접 빌드하기

아직 출시되지 않은 변경을 써 보려면 이 저장소에서 직접 빌드합니다. JDK 21이 필요합니다.

1. 플러그인 파일을 만듭니다.

   ```bash
   ./gradlew buildPlugin
   ```

2. IDE에서 `Settings > Plugins`를 열고, 톱니바퀴 메뉴에서 `Install Plugin from Disk...`를 고릅니다.
3. `build/distributions`에 생긴 zip 파일을 고릅니다.

## 쓰는 법

| 동작 | 결과 |
|---|---|
| 마우스 올리기 | 자막이 멈추고 전체 제목이 보임 |
| 클릭 | 커밋 창 열기 |
| 우클릭 | 다음 뉴스, 오늘 방송 종료, 설정 |

다른 앱을 보는 동안에는 자막도 멈춥니다.

## 설정

`Settings > Tools > Commit Newsroom`에서 바꿉니다. 끈 자막과 오늘 끝낸 방송도 여기서 다시 켭니다.

| 항목 | 기본값 |
|---|---|
| 뉴스 자막 켜기 | 켜짐 |
| 오늘 방송 종료 | 꺼짐 (다음 날 저절로 다시 시작) |
| 뉴스 언어 | IDE와 같게 |
| 자막 폭 | 360px |
| 제목 교체 간격 | 6초 |
| 제목이 바뀔 때 밀어 올리는 효과 | 켜짐 |
| 재난 단계에서 딱지 깜빡이기 | 켜짐 |
| 단계 기준 | 위 표의 값 |

## 언어

처음에는 IDE가 한국어면 한국어로, 아니면 영어로 뉴스가 나옵니다. 메뉴와 설정 화면은 항상 IDE 언어를 따릅니다. 뉴스 언어만 바꾸려면 설정의 `뉴스 언어`(영어 화면에서는 `Headline language`)에서 고릅니다.

### 터미널에서 바꾸기

macOS와 Linux에서는 아무 터미널에서나 낱말 하나만 쳐도 바뀝니다.

```bash
korea
```

```bash
english
```

`newsroom auto`를 치면 다시 IDE 언어를 따릅니다. 플러그인이 설치된 열려 있는 IDE 모두에 1초쯤 뒤 적용됩니다.

이 명령들은 플러그인에 들어 있지 않습니다. 아래 두 줄을 한 번만 실행해 설치합니다. `~/.local/bin`이 `PATH`에 있어야 합니다.

```bash
mkdir -p ~/.local/bin && curl -fsSL https://raw.githubusercontent.com/ahin042/commit-newsroom/main/bin/newsroom -o ~/.local/bin/newsroom && chmod +x ~/.local/bin/newsroom
```

```bash
ln -s newsroom ~/.local/bin/korea; ln -s newsroom ~/.local/bin/english
```

명령은 `~/.commit-newsroom` 파일에 낱말 하나만 적습니다. 플러그인은 그 파일을 읽기만 합니다.

## 푸시 뉴스가 안 나올 때

브랜치에 업스트림이 연결되어 있지 않으면 푸시 안 한 커밋 수를 알 수 없어 관련 뉴스가 나오지 않습니다. 한 번만 연결하면 됩니다.

```bash
git push -u origin HEAD
```

## 문구 바꾸기

모든 뉴스는 [`headlines/ko.txt`](src/main/resources/headlines/ko.txt)와 [`headlines/en.txt`](src/main/resources/headlines/en.txt)에 한 줄에 하나씩 있습니다.

```text
[딱지] 제목 | 조건, 조건
[교통] 푸시 대기 커밋 {commits}개, 극심한 정체 | commits>=3
```

`{lines}`, `{hours}`, `{commits}` 자리에 지금 값이 들어갑니다. 쓸 수 있는 조건은 파일 맨 위에 적혀 있습니다. 고친 뒤 다시 빌드하면 반영됩니다.

## 개인정보

어떤 정보도 모으지 않고 네트워크에 연결하지도 않습니다. 보여주는 값은 모두 내 컴퓨터의 Git에서 읽습니다.

## 개발

| 명령 | 하는 일 |
|---|---|
| `./gradlew runIde` | 플러그인이 설치된 IDE 실행 |
| `./gradlew build` | 빌드와 테스트 |
| `./gradlew verifyPlugin` | WebStorm 2025.3.4, IntelliJ IDEA 2026.3.2와의 호환성 검사 |

`verifyPlugin`은 처음 실행할 때 두 IDE를 합쳐 2.5GB가량 내려받습니다.

코드는 `src/main/kotlin/dev/commitnews`에 있습니다.

| 폴더 | 내용 |
|---|---|
| `core` | 단계 판정, 문구 고르기, 방송 순서 (IDE 없이 동작) |
| `git` | Git 값 수집 |
| `ui` | 상태바 자막 |
| `settings` | 설정값과 설정 화면 |

플러그인 이름은 `gradle.properties`의 `pluginName`에서 바꿉니다. `README.md`와 `README.ko.md`에 적힌 이름은 따로 고쳐야 합니다.

## 라이선스

[MIT](LICENSE)
