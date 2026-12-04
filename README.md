# LastFrontier

**LastFrontier**는 Minecraft에서 팀 배틀로얄 경기를 운영하는 서버 플러그인입니다. 로비에서 팀을 꾸리고, 좁아지는 자기장 안에서 보급을 확보하며, 기절한 팀원을 구조해 마지막까지 살아남는 것이 목표입니다.

기본 설정은 **2팀**, **2명 이상**, **경기당 최대 20분**입니다. 팀 수, 참가 인원, 자기장과 보급 규칙은 서버에서 조정할 수 있습니다.

## 경기 진행

1. **로비에서 준비** — `팀 선택 및 준비` 단말기를 우클릭해 준비 화면을 엽니다. 설정에 따라 팀을 직접 선택하거나 자동으로 배정받습니다. 시작 조건을 충족하고 참가자가 모두 준비하면 카운트다운이 시작됩니다.
2. **안전 구역으로 이동** — 경기 월드에 입장하면 자기장이 단계적으로 좁아집니다. 안전 구역 밖에서는 피해를 받으며, 나침반을 우클릭해 자기장이나 보급을 추적할 수 있습니다. 보급 위치는 붉은 연막으로 표시됩니다.
3. **팀원 구조** — 기절한 아군을 가까이에서 우클릭하면 구조를 시작합니다. 진행 상황은 보스바에 표시되며, 최종 탈락한 플레이어의 장비와 아이템은 전리품 상자에서 획득할 수 있습니다.
4. **승리 판정과 결과** — 마지막까지 살아남은 팀이 승리합니다. 기본 설정에서는 경기 시작 18분 후 서든데스가 시작되며, 20분에 도달하면 팀별로 기절하지 않은 인원 수, 기절 상태를 포함한 생존 인원 수, 남은 체력 비율의 합을 차례로 비교합니다. 세 기준 모두 같으면 무승부입니다. 로비의 `지난 경기 결과`에서 팀과 플레이어별 피해량, 처치, 기절 기록을 볼 수 있습니다.

## 실행 환경

- **빌드** — JDK 17, Gradle Wrapper
- **서버** — 플러그인은 Minecraft 1.20.1의 Spigot API를 사용하며, 저장소에는 Forge 모드와 Bukkit 플러그인을 함께 실행하는 Arclight용 서버 스크립트가 있습니다.
- **선택 연동** — ProtocolLib는 클라이언트 자기장 및 기절 자세 동기화에 사용됩니다. Forge 환경에 TaCZ가 설치되어 있으면 기절 상태에서 총기 조작을 제한하는 연동이 활성화될 수 있습니다.

## 빌드 및 설치

저장소 루트에서 운영체제에 맞는 명령을 실행합니다.

```powershell
# Windows PowerShell
cd plugin
.\gradlew.bat build
```

```bash
# macOS / Linux
cd plugin
./gradlew build
```

1. 생성된 `plugin/build/libs/LastFrontier.jar`를 Arclight 서버의 `plugins/`에 복사합니다.
2. 서버를 시작해 `plugins/LastFrontier/` 아래에 기본 설정 파일을 생성합니다.
3. 서버에 접속해 로비의 준비 단말기를 사용합니다. 운영자는 `/lf status`로 현재 상태를 확인할 수 있습니다.

저장소의 로컬 서버 구성(`server/`)을 사용하는 경우, `plugin/`에서 `.\gradlew.bat deployToServer` 또는 `./gradlew deployToServer`를 실행하면 JAR를 빌드해 `server/plugins/`로 복사합니다. [서버 실행 스크립트](server/)에 필요한 Arclight JAR와 JVM 인자 파일은 별도로 준비합니다.

## 서버 설정

| 파일 | 설정 내용 |
| --- | --- |
| [`config.yml`](plugin/src/main/resources/config.yml) | 로비와 경기 월드, 참가 인원, 팀, 제한 시간, 서든데스, 전투 및 기절 규칙 |
| [`border.yml`](plugin/src/main/resources/border.yml) | 자기장 단계별 크기와 시간, 외부 피해, 파티클 표시 |
| [`supply.yml`](plugin/src/main/resources/supply.yml) | 보급 등장 시점, 위치, 보급품, 연막 |
| [`loot.yml`](plugin/src/main/resources/loot.yml) | 블록별 커스텀 드롭 |

로비 월드와 경기 월드는 분리됩니다. 기본 설정에서는 경기 구역 9개를 모두 사용한 뒤 다음 경기 시작 시 경기 월드를 재생성하므로, 영구 보존할 건축물은 로비 월드에 두세요.

## 운영 명령어

`/lf` 명령어에는 `lastfrontier.admin` 권한이 필요합니다. 기본적으로 서버 OP가 사용할 수 있습니다.

| 명령어 | 기능 |
| --- | --- |
| `/lf start` · `/lf stop` | 경기 수동 시작 및 종료 |
| `/lf status` · `/lf debug` | 경기 상태 및 진단 정보 확인 |
| `/lf border status` · `/lf border next` | 자기장 상태 확인 및 다음 단계 진행 |
| `/lf supply status` · `/lf supply spawn` | 보급 상태 확인 및 수동 생성 |
| `/lf kit edit` · `/lf kit give` · `/lf kit status` | 시작 장비 편집, 지급, 상태 확인 |

## 개발

- [플러그인 소스](plugin/src/main/java/org/plugin/lastfrontier)
- [JUnit 테스트](plugin/src/test/java/org/plugin/lastfrontier)

`plugin/`에서 Windows는 `.\gradlew.bat test`, macOS와 Linux는 `./gradlew test`로 테스트를 실행할 수 있습니다.
