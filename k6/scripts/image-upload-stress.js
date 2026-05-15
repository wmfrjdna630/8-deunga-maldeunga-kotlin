import http from 'k6/http';
import { check, sleep } from 'k6';
import { FormData } from 'https://jslib.k6.io/formdata/0.0.2/index.js';
import { login, BASE_URL } from './helpers/auth.js';

export const options = {
  scenarios: {
    image_upload_peak: {
      executor: 'ramping-arrival-rate',
      startRate: 10,       // 💡 처음엔 10 RPS로 낮게 시작해서 성공 확인부터 합시다.
      timeUnit: '1s',
      preAllocatedVUs: 50,
      maxVUs: 500,
      stages: [
        { duration: '30s', target: 50 }, 
        { duration: '1m', target: 250 }, // 피크 250 RPS 도달
        { duration: '2m', target: 250 },
      ],
    },
  },
  summaryTrendStats: ['avg', 'min', 'med', 'max', 'p(95)', 'p(99)'],
  thresholds: {
    http_req_duration: [
      'p(95)<700',
      'p(99)<2000'
    ], // 목표: p95 700ms 이내
  },
};

const binFile = open('/scripts/test-image.jpg', 'b');

export function setup() {
  const token = login('buyer1@k6.test', 'Test1234!');
  return { token };
}

export default function (data) {
    const url = `${BASE_URL}/api/auctions`; 
    const fd = new FormData();
  
    // 1. 이미지 파트
    fd.append('image', http.file(binFile, 'test-image.jpg', 'image/jpeg'));
  
    // 2. JSON 파트 (영문 데이터로 인코딩 에러 방지)
    const auctionRequest = {
      title: "K6 S3 Load Test",      // 💡 영문으로 변경
      description: "S3 upload test", // 💡 영문으로 변경
      startPrice: 10000,
      bidUnit: 1000,
      startedAt: "2026-05-14T00:00:00", //
      endedAt: "2026-12-31T23:59:59"
    };
    
    // JSON 문자열을 application/json으로 명시하여 전송
    fd.append('request', http.file(JSON.stringify(auctionRequest), 'request.json', 'application/json'));
  
    const params = {
      timeout: '2s',
      headers: {
        'Content-Type': 'multipart/form-data; boundary=' + fd.boundary,
        'Authorization': `Bearer ${data.token}`,
      },
    };
  
    const res = http.post(url, fd.body(), params);
  
    if (res.status !== 201) {
      console.log(`[FAIL] ${res.status} - ${res.body}`);
    }
  
    check(res, { 'create success (201)': (r) => r.status === 201 });
    sleep(1);
  }