# JetBrains Marketplace에 올리기

첫 버전은 웹에서 직접 올려야 합니다. 그다음 버전부터는 명령으로 올릴 수 있습니다.

## 1. 서명 열쇠 만들기 (한 번만)

서명하지 않은 플러그인은 설치할 때 경고가 뜰 수 있습니다. 열쇠는 저장소 밖에 둡니다.

비밀번호를 정해 비밀번호 관리 앱에 먼저 저장하고, 아래 첫 줄을 실행한 뒤 붙여넣고 Enter를 누릅니다. 화면에는 보이지 않습니다(zsh 기준). 나머지 명령도 같은 터미널 창에서 실행해야 합니다.

```bash
read -rs "PRIVATE_KEY_PASSWORD?열쇠 비밀번호: " && export PRIVATE_KEY_PASSWORD
```

```bash
mkdir -p ~/.commit-newsroom-signing && chmod 700 ~/.commit-newsroom-signing
```

```bash
/usr/bin/openssl genpkey -aes-256-cbc -algorithm RSA -pkeyopt rsa_keygen_bits:4096 -pass env:PRIVATE_KEY_PASSWORD -out ~/.commit-newsroom-signing/private.pem
```

```bash
/usr/bin/openssl req -key ~/.commit-newsroom-signing/private.pem -passin env:PRIVATE_KEY_PASSWORD -new -x509 -days 3650 -subj "/CN=Commit Newsroom" -out ~/.commit-newsroom-signing/chain.crt
```

이미 쓰고 있는 열쇠가 있으면 다시 만들지 마세요. 위 명령은 기존 열쇠를 덮어씁니다.

## 2. 올릴 파일 만들기

터미널을 새로 열었다면 1번의 첫 줄로 비밀번호를 다시 입력한 뒤 실행합니다.

```bash
./gradlew clean signPlugin -PcommitNewsroomSigningDir=$HOME/.commit-newsroom-signing && ls build/distributions/*-signed.zip
```

열쇠 파일이 비어 있으면 `BUILD SUCCESSFUL`이 나와도 서명은 건너뛰어집니다. 마지막 줄에 `-signed.zip` 이름이 보이는지 꼭 확인하세요.

`build/distributions`에 생긴 `-signed.zip` 파일을 올립니다.

## 3. 첫 버전 올리기

<https://plugins.jetbrains.com>에 JetBrains 계정으로 로그인하고, 계정 메뉴에서 **Upload plugin**을 고릅니다. 처음이면 개발자 약관 동의와 제작자(Vendor) 정보 입력이 먼저 나옵니다.

| 항목 | 넣을 값 |
|---|---|
| Plugin file | `commit-news-1.0.0-signed.zip` |
| License | MIT |
| Source code URL | https://github.com/ahin042/commit-newsroom |
| Tags | VCS, Fun Stuff, Productivity |
| Channel | 비워 두기 (정식 공개) |

제작자 정보에는 실제로 연결되는 웹사이트와 메일 주소가 필요합니다. 유럽 소비자법에 따른 판매자(trader) 여부도 직접 골라야 합니다.

올린 뒤 플러그인 페이지의 **Media**에 `docs/marketplace`의 그림 네 장을 번호 순서로 넣습니다. JetBrains가 직접 심사하며, 근무일로 3~4일이 지나도 소식이 없으면 marketplace@jetbrains.com에 문의합니다.

## 4. 다음 버전 올리기

1. `gradle.properties`의 `pluginVersion`을 올립니다. 같은 버전은 다시 올릴 수 없습니다.
2. `plugin.xml`의 `<change-notes>`를 이번에 바뀐 내용으로 고칩니다.
3. `./gradlew build verifyPlugin`이 통과하는지 확인합니다.
4. Marketplace 프로필의 **My Tokens**에서 만든 토큰을 입력하고 올립니다.

```bash
read -rs "PUBLISH_TOKEN?토큰: " && export PUBLISH_TOKEN
```

```bash
./gradlew publishPlugin -PcommitNewsroomSigningDir=$HOME/.commit-newsroom-signing
```

열쇠, 비밀번호, 토큰은 저장소에 커밋하지 마세요. `pluginId`는 한 번 올리면 바꿀 수 없습니다.
