# 10주차 필수 미션 — Spring Boot, EC2, RDS

## 1. 내 PC에서 준비

IntelliJ에서 movie 프로젝트를 JDK 21로 연다. gradlew.bat가 있는 movie 폴더의 PowerShell에서 실행한다.

    git fetch origin
    git switch --track origin/week-10
    .\gradlew.bat build
    Get-Item .\build\libs\movie-app.jar
    Start-Process .\build\reports\tests\test\index.html

로컬 변경은 전환 전에 커밋 또는 stash로 보관한다. 기본 프로필 local은 기존 umc_movie DB를 사용한다. IntelliJ 환경변수에 DB_PASSWORD와 JWT_SECRET을 넣는다. JWT_ACCESS_EXPIRATION은 생략하면 3600초다. .env.example은 키 목록 참고용이며 Spring이 .env를 자동으로 읽지는 않는다.

운영은 SPRING_PROFILES_ACTIVE=prod로 선택한다. DB_HOST, DB_USER, DB_PASSWORD, JWT_SECRET, FRONTEND_ORIGIN을 전달한다. DB_NAME 기본값은 movie_db다. 운영 스키마 정책은 validate, SQL 자동 초기화는 never다.

## 2. AWS 콘솔에서 리소스 준비

생성 전에 Billing의 Free Tier·크레딧·예상 비용을 확인하고 예산 알림을 설정한다.

| 리소스 | 설정 |
| --- | --- |
| 리전/VPC | EC2와 RDS를 같은 리전·VPC에 배치 |
| EC2 | Amazon Linux 2023, 작은 인스턴스, 퍼블릭 IPv4가 있는 퍼블릭 서브넷, 인터넷 게이트웨이 경로 |
| EC2 보안 그룹 | SSH 22 소스는 내 IP/32. TCP 8080은 실습 접근에 필요한 소스로 설정 |
| 키 페어 | .pem은 프로젝트 밖에 보관 |
| RDS | MySQL, 초기 DB 이름 movie_db, 사용 가능한 작은 인스턴스·스토리지 |
| RDS 연결 | 퍼블릭 액세스 끔. EC2와 통신 가능한 VPC·서브넷 |
| RDS 보안 그룹 | TCP 3306 소스에 EC2 보안 그룹 ID 지정 |

RDS가 Available이 되면 엔드포인트를 기록한다. EC2의 현재 퍼블릭 IPv4도 확인한다. 아래 <...>는 실제 값으로 바꾼다.

## 3. JAR과 스키마 복사

PC의 movie 폴더에서 실행한다.

    scp -i "<키 파일 전체 경로>" .\build\libs\movie-app.jar ec2-user@<EC2_PUBLIC_IP>:~/movie-app.jar
    scp -i "<키 파일 전체 경로>" .\docs\sql\01_schema.sql ec2-user@<EC2_PUBLIC_IP>:~/01_schema.sql
    ssh -i "<키 파일 전체 경로>" ec2-user@<EC2_PUBLIC_IP>

## 4. EC2에서 DB 준비

아래부터는 SSH로 접속한 EC2의 Bash에서 실행한다.

    sudo dnf install -y java-21-amazon-corretto-headless mariadb105
    java -version
    mysql --version
    export DB_HOST='<RDS_ENDPOINT>'
    export DB_PORT=3306
    export DB_NAME=movie_db
    export DB_USER='<RDS 사용자>'
    mysql -h "$DB_HOST" -P "$DB_PORT" -u "$DB_USER" -p "$DB_NAME" < ~/01_schema.sql

DB 암호는 프롬프트에 입력한다. SQL은 비어 있는 새 movie_db에 최초 한 번 적용한다. 기존 테이블이 있으면 SHOW CREATE TABLE로 파일과 비교한다. 스키마는 9주차 엔티티의 member/rating/favorite와 고유 제약·외래 키를 포함한다.

## 5. EC2에서 서버 실행

같은 SSH 세션에서 계속 실행한다. JWT 키는 안전하게 생성·보관한 최소 32바이트의 무작위 문자열을 사용한다. 현재 구현은 문자열의 UTF-8 바이트로 서명한다.

    export SPRING_PROFILES_ACTIVE=prod
    export JWT_ACCESS_EXPIRATION=3600
    export FRONTEND_ORIGIN='http://localhost:5173'
    read -r -s -p 'DB password: ' DB_PASSWORD
    echo
    export DB_PASSWORD
    read -r -s -p 'JWT secret: ' JWT_SECRET
    echo
    export JWT_SECRET
    umask 077
    nohup java -jar ~/movie-app.jar > ~/movie-app.log 2>&1 &
    echo $! > ~/movie-app.pid
    tail -n 50 ~/movie-app.log
    curl -I http://localhost:8080/swagger-ui.html

FRONTEND_ORIGIN은 브라우저 프론트의 실제 Origin으로 바꾼다. 여러 주소는 쉼표로 구분하며 경로와 끝의 슬래시는 붙이지 않는다. 운영에서는 허용할 주소만 지정한다.

Started MovieApplication을 확인한다. DB 연결 실패 시 RDS 엔드포인트·VPC·보안 그룹·사용자·DB 이름을 점검한다. 재배포 시 저장된 PID와 프로세스를 확인하고 해당 앱을 종료한 뒤 환경변수를 다시 설정해 실행한다.

SSH에서 exit로 나간 뒤 PC 브라우저에서 http://<EC2_PUBLIC_IP>:8080/swagger-ui.html 을 연다. 외부 접속 실패 시 EC2 퍼블릭 IP·8080 인바운드·앱 로그·0.0.0.0 바인딩을 확인한다. HTTPS 웹 프론트와 연결할 때는 API의 HTTPS 구성도 필요하다.

## 6. Postman에서 필수 요청 확인

Environment의 baseUrl을 http://<EC2_PUBLIC_IP>:8080 으로 설정한다. URL은 {{baseUrl}}로 시작한다. 새 테스트 계정을 쓰고 토큰·암호·개인 이메일은 촬영에서 가린다.

| 순서 | 요청 | 결과 |
| --- | --- | --- |
| 1 | POST /members, email/password/nickname | 201, result.memberId 기록 |
| 2 | POST /auth/login, 같은 email/password | 200, result.accessToken을 로컬 accessToken 변수에 저장 |
| 3 | GET /members/me, Authorization 없음 | 401 AUTH401_2 |
| 4 | GET /members/me, Bearer {{accessToken}} | 200 본인 정보 |
| 5 | GET /favorites, 같은 토큰 | 새 계정의 빈 result 배열 |
| 6 | POST /ratings, 같은 토큰 | 201 |
| 7 | GET /members/{memberId}/ratings | 200 등록한 평점. 공개 API |
| 8 | POST /favorites, 같은 토큰 | 201 |
| 9 | GET /favorites/550 및 GET /favorites, 같은 토큰 | 200 등록 상태와 목록 |
| 10 | POST /favorites를 동일하게 재전송 | 409 FAVORITE409_1 |
| 11 | POST /ratings를 동일하게 재전송 | 409 RATING409_1 |

평점 Body → raw → JSON

    {"movieId":550,"score":5,"comment":"10주차 배포 확인"}

즐겨찾기 Body → raw → JSON

    {"movieId":550}

쓰기 API의 회원은 토큰에서 결정한다. HTTP 상태와 isSuccess/code/message/result를 함께 확인한다. Postman과 Android 앱은 브라우저 CORS를 강제하지 않으므로 허용한 브라우저 프론트에서도 요청을 확인한다. 아래 Bash 명령은 인증 헤더 사전 요청을 검사한다.

    curl -i -X OPTIONS 'http://<EC2_PUBLIC_IP>:8080/favorites' -H 'Origin: http://localhost:5173' -H 'Access-Control-Request-Method: POST' -H 'Access-Control-Request-Headers: authorization,content-type'

Access-Control-Allow-Origin이 설정한 Origin과 같은지 확인한다.

## 7. 제출 기록과 정리 계획

- 배포 API 주소와 Swagger 화면
- build 성공 및 전체 테스트 통과 화면
- EC2 시작 로그, SSH 종료 후 외부 API 요청 성공
- 회원가입 201, 로그인 200, 무토큰 me 401, 토큰 me 200
- 평점/즐겨찾기 등록·조회, 빈 배열, 중복 409의 상태와 code
- 운영 validate/never 및 CORS 설정. 비밀번호·JWT·키 파일은 가림
- 실제 AWS 비용 예상치·현재 사용량, 리소스 정리 날짜, 짧은 최종 회고

| 대상 | 정리 계획 |
| --- | --- |
| EC2 | 제출 확인 후 중지/종료 날짜, 연결 EBS 삭제 여부 |
| RDS | 제출 확인 후 삭제 날짜, 최종 스냅샷 보존 여부 |
| 잔여 리소스 | EBS·스냅샷·퍼블릭 IPv4/Elastic IP 등 과금 항목 확인 |

중지한 리소스도 스토리지 비용이 남을 수 있다. RDS는 중지 후 자동 재시작될 수 있으므로 삭제 또는 재점검 날짜를 적는다. 삭제 전 필요한 데이터를 보관한다.

트러블슈팅은 실제 발생한 사례를 증상 → 확인한 로그/설정 → 원인 → 수정 → 재검증 순서로 적는다. AWS 실서버 확인 전 항목은 미검증으로 기록한다.

[로컬 빌드·테스트 검증 기록](VERIFICATION.md)
