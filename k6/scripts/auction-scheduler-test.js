import {check, sleep} from 'k6';
import http from 'k6/http';

export const options = {
    stages: [
        { duration: '10s', target: 50 },  // 10초 동안 유저 50명까지 증가
        { duration: '40s', target: 50 },  // 40초 동안 유지 (이 도중 30초 시점에 백그라운드 1만 건 마감 발생!)
        { duration: '10s', target: 0 },   // 종료
    ],
    thresholds: {
        'http_req_duration': ['p(95)<500', 'p(99)<1000'],
    },
    summaryTrendStats: ['avg', 'min', 'med', 'max', 'p(90)', 'p(95)', 'p(99)'],
};

const BASE_URL = 'http://localhost:8080/api/v1';

export function setup() {
    let tokens = [];
    for (let i = 1; i <= 10; i++) {
        const payload = JSON.stringify({ email: `buyer-perf${i}@k6.test`, password: 'Test1234!' });
        const res = http.post(`${BASE_URL}/users/login`, payload, { headers: { 'Content-Type': 'application/json' } });
        if (res.status === 200) {
            tokens.push(JSON.parse(res.body).data.accessToken);
        }
    }
    return { tokens: tokens };
}

export default function (data) {
    // if (data.tokens.length === 0) return;
    if (!data.tokens || data.tokens.length === 0) {
        console.error("[K6 에러] 인증 토큰이 비어있습니다. setup 단계를 확인하세요.");
        sleep(5);
        return;
    }
    const tokenIdx = (__VU - 1) % data.tokens.length;
    const params = {
        headers: {
            'Content-Type': 'application/json',
            'Authorization': `Bearer ${data.tokens[tokenIdx]}`,
        },
    };

    const res = http.get(`${BASE_URL}/auctions`, params);
    check(res, { 'status is 200': (r) => r.status === 200 });

    sleep(1);
}
