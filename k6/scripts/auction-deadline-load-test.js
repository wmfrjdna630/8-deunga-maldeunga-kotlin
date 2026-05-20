import {check, sleep} from 'k6';
import http from 'k6/http';
import {authHeaders, BASE_URL, login} from './helpers/auth.js';

/**
 * 테스트 시나리오:
 * 1. 10초 동안 VU 50명까지 증가 (Ramp-up)
 * 2. 40초 동안 VU 50명 유지 (Steady-state) - 이 과정 중 30초 시점에 서버에서 1만건 경매 마감 폭발
 * 3. 10초 동안 종료 (Ramp-down)
 */
export const options = {
    stages: [
        { duration: '10s', target: 50 },
        { duration: '40s', target: 50 },
        { duration: '10s', target: 0 },
    ],
    thresholds: {
        'http_req_duration': ['p(95)<500', 'p(99)<1000'],
    },
    summaryTrendStats: ['avg', 'min', 'med', 'max', 'p(90)', 'p(95)', 'p(99)'],
};

// Setup 단계에서 토큰 사전 수집
export function setup() {
    const tokens = [];
    console.log(`[SETUP] Authenticating users at ${BASE_URL}...`);

    for (let i = 1; i <= 10; i++) {
        const email = `buyer-perf${i}@k6.test`;
        const password = 'Test1234!';
        
        const token = login(email, password);
        if (token) {
            tokens.push(token);
        }
    }

    if (tokens.length === 0) {
        // [방어] 토큰 수집 실패 시 무한 공회전 방지
        throw new Error("No tokens acquired. Performance test cannot proceed. Check if seeding was successful.");
    }

    return { tokens };
}

export default function (data) {
    // VU 번호에 맞춰 토큰 순환 배분
    const tokenIndex = (__VU - 1) % data.tokens.length;
    const token = data.tokens[tokenIndex];

    if (!token) {
        console.error(`[VU-${__VU}] No token available. Waiting...`);
        sleep(1);
        return;
    }

    const params = authHeaders(token);

    // 메인 부하: 경매 목록 조회 (Foreground API 방어력 측정)
    // 서버는 ApiResponse<T> 구조이므로 result 필드 유무 확인
    const res = http.get(`${BASE_URL}/api/auctions`, params);

    check(res, {
        'is status 200': (r) => r.status === 200,
        'has result': (r) => r.json('result') !== null,
    });

    // 1초마다 지속적인 요청 발생
    sleep(1);
}

export function teardown(data) {
    console.log('[TEARDOWN] Load test finished.');
}
