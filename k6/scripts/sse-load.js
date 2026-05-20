import http from 'k6/http';
import { sleep } from 'k6';

export const options = {

    stages: [
        { duration: '30s', target: 100 },
        { duration: '1m', target: 300 },
        { duration: '1m', target: 500 },
        { duration: '30s', target: 700 },
        { duration: '1m', target: 700 },
        { duration: '30s', target: 0 },
    ],

    thresholds: {
        http_req_failed: ['rate<0.01'],
    },
};

export default function () {

    const auctionId = (__VU % 10) + 1;

    const response = http.get(
        `http://backend:8080/api/sse/auction/${auctionId}`,
        {
            headers: {
                Accept: 'text/event-stream',
            },

            timeout: '70m',
        }
    );

    sleep(60);
}