# 10주차 검증 기록

- 기준 코드 — week-9, 4c23cf372f7565e2ddcfe002d940245f31ce0543
- 실행 환경 — Linux, JDK 21, Gradle 9.8.2
- 실행 명령 — bash gradlew build --no-daemon --console=plain
- 결과 — BUILD SUCCESSFUL, 테스트 총 34개 통과
- 산출물 — movie/build/libs/movie-app.jar, 약 58 MB

| 테스트 | 개수 | 확인 |
| --- | --- | --- |
| 기존 Week8IntegrationTest | 26 | 회원·인증·평점·즐겨찾기 흐름 |
| 기존 RatingServiceTest | 2 | 중복·소유권 검사 |
| 기존 RatingApiIntegrationTest | 2 | 무토큰 401·토큰 201 |
| 기존 MovieApplicationTests | 1 | 테스트 컨텍스트 시작 |
| ProductionConfigIntegrationTest | 3 | 운영 validate/never, 허용·거부 Origin, Swagger 공개·보호 조회 401 |

운영 프로필 회귀 테스트는 전용 H2 DB와 테스트 JWT 키를 사용한다. JAR에는 MySQL 드라이버가 포함되고 H2는 포함되지 않는다. 실제 RDS MySQL의 스키마 검증, EC2 실행, 외부 HTTP·브라우저 접속, SSH 종료 후 동작은 미검증이다.

AWS 배포는 DEPLOY.md 순서로 진행하고 실제 결과로 제출 기록을 채운다. 자동 테스트 결과를 AWS 배포 성공 증거로 사용하지 않는다.
