---
name: open-pr
description: 작업 브랜치의 변경을 팀 규칙대로 커밋하고 develop 대상 PR을 만든다(열린 PR이 있으면 갱신). 사용자가 /open-pr을 입력할 때만 사용한다.
argument-hint: "[이슈 번호] [--draft]"
disable-model-invocation: true
---

# Open PR

push와 PR 생성은 팀원에게 공개되는 작업이다. **계획을 보여주고 확인받기 전에는 아무것도 push하지 않는다.**

## 0. 준비

- `gh auth status`가 실패하면 멈추고 `gh auth login`을 안내한다.
- 이슈 번호: `$ARGUMENTS` → 현재 브랜치 이름(`feat/#3-...`) 순으로 찾는다. 없으면 묻는다. 이슈를 새로 만들거나 추측하지 않는다.
- `gh issue view <이슈> --json title,labels,state`로 열린 이슈인지 확인한다.

## 1. 브랜치

- 형식: `<태그>/#<이슈번호>-<영문-kebab-설명>` (예: `feat/#3-group-buy-create`). 태그는 `CLAUDE.md` Git 섹션 목록.
- 현재 브랜치가 `develop`/`main`이면 새 브랜치를 만든다: 작업 트리가 깨끗하면 `git fetch origin develop && git switch -c <브랜치> origin/develop`, 변경이 있으면 `git switch -c <브랜치>`로 현재 위치에서 만들고 `origin/develop`보다 뒤처졌는지 보고한다.
- PR 대상은 항상 `develop`.

## 2. 검증 (증거만 쓴다)

```bash
./gradlew compileKotlin compileTestKotlin -q
./gradlew test --tests "<이번 변경과 관련된 테스트>"
```

- 컴파일이 실패하면 멈추고 오류를 보여준다.
- `MoguApplicationTests`가 로컬 MySQL이 없어 실패하면 "검증 못 함"으로 적는다. 통과로도 결함으로도 쓰지 않는다(CI에서 MySQL로 돈다).
- 돌리지 않은 테스트를 통과했다고 쓰지 않는다.

## 3. 계획을 보여주고 확인받기

한 번에 보여준다:

1. 브랜치명
2. 커밋 분할 계획 (`commit` 스킬 규칙: 관심사 하나, 의존 순서, 메시지 형식)
3. 커밋하지 않을 파일
4. PR 제목·본문 초안
5. 열린 PR이 있으면(`gh pr view --json number,url,body`) "기존 PR #n 갱신"으로 표시

## 4. 실행 (확인받은 뒤)

1. `commit` 스킬 절차대로 커밋한다.
2. 본문을 `_workspace/pr-body.md`에 쓴다(gitignore됨).
3. push와 PR:

```bash
git push -u origin <브랜치>
gh pr create --base develop --head <브랜치> --title "<제목>" --body-file _workspace/pr-body.md --label "<라벨>" --assignee @me [--draft]
```

- 라벨은 연관 이슈의 라벨 그대로: `gh issue view <이슈> --json labels --jq '[.labels[].name] | join(",")'`. 라벨이 없으면 `--label`을 뺀다.
- 브랜치당 PR 하나. 열린 PR이 있으면 새로 만들지 않고, push 후 "변경 사항"에 새 커밋 내용을 더해 `gh pr edit <번호> --body-file _workspace/pr-body.md`. 다른 섹션은 지우지 않는다.
- push가 거부되면: 본인 브랜치는 `git pull --rebase`, 충돌 나면 `git rebase --abort` 후 보고. force push 금지.

## PR 제목

`<type>: <한국어 설명>`. 이슈 번호는 넣지 않는다(본문에 쓴다). 커밋이 여러 개면 PR 전체를 대표하는 한 줄.

## PR 본문

`.github/PULL_REQUEST_TEMPLATE.md`의 섹션 제목을 그대로 두고 내용만 채운다.

- **작업 내용**: 첫 줄에 `> Closes #<이슈번호>`. 무엇을, 왜 했는지 리뷰어가 diff를 열기 전에 이해할 수 있게.
- **변경 사항**: 파일·API 단위로.
  - 새·변경 API: `METHOD /path: 한 줄 설명`, 주요 응답 필드, 권한(비로그인 허용 여부), 오류 응답
  - 엔티티·컬럼 변경이 있으면 그 내용과 함께 넣은 마이그레이션 파일(V<번호>__<설명>.sql). 마이그레이션이 빠졌으면 ddl-auto=validate로 기동이 실패한다.
- **테스트 방법**: 실제로 돌린 명령과 결과, 그리고 **검증 못 한 것**과 이유.
- **참고사항**: 판단이 필요했던 결정, 리뷰어가 확인할 것. 없으면 비운다.

## 끝나면

PR URL, 커밋 목록(해시·메시지), 커밋하지 않은 파일을 보여준다.
