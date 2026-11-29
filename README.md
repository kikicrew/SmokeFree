# 금연 도우미

금연을 돕는 개인용 안드로이드 앱. Android 11 이상. 권한 없음, 모든 기록은 휴대폰 안에만 저장.

## 기능
- **방식 선택**: 바로 끊기 / 서서히 줄이기 (하루 허용량이 목표일까지 줄어듦)
- **홈**: 무흡연 시간, 아낀 돈, 덜 피운 담배, 이겨낸 충동, 지금까지 담배에 쓴 돈, 몸의 회복 단계
- **충동 대처**: 3분 타이머, 호흡 안내, 할 일 제안, 내 금연 이유
- **기록**: 흡연·충동 기록, 최근 7일 그래프, 자주 생각나는 상황과 시간
- **목표**: 아낀 돈으로 할 일, 배지
- 금연상담전화(1544-9030) 바로가기

## 배터리
백그라운드에서 하는 일이 없다. 홈 시계는 1분에 한 번만 갱신하고, 호흡 원은 초당 30번 이하로
그리다가 3분이 지나면 멈춘다.

## 빌드·설치
로컬에서 빌드하지 않는다(경로의 한글 때문에 AGP가 거부함). push 하면 GitHub Actions가
단위 테스트와 빌드를 하고 Releases(`build-N`)에 `SmokeFree.apk`를 올린다.

```powershell
gh release download build-1 -p SmokeFree.apk
```

```powershell
adb install -r SmokeFree.apk
```

## 구조 (`app/src/main/java/com/my/smokefree`)
- `Logic.kt` — 계산 전부 (안드로이드 의존 없음, `app/src/test`에서 검사)
- `Store.kt` — 저장
- `MainActivity.kt` — 탭 틀 / `HomeScreen.kt`, `RecordScreen.kt`, `GoalScreen.kt`, `PlanForm.kt`
- `CravingActivity.kt` — 충동 대처 화면
- `Ui.kt`, `Views.kt` — Material You 색과 부품, 직접 그리는 뷰
