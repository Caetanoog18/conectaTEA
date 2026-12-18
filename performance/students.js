import http from 'k6/http';
import {fail, sleep} from 'k6';
import {Counter, Rate, Trend} from 'k6/metrics';

const baseUrl = `http://127.0.0.1:${__ENV.WEB_PORT || '8090'}`;
const institutionId = __ENV.INSTITUTION_ID;
const pageSize = 20;

const listDuration = new Trend('student_list_duration', true);
const listFailures = new Rate('student_list_failures');
const listRequests = new Counter('student_list_requests');

export const options = {
    vus: Number(__ENV.VUS || 1),
    duration: __ENV.DURATION || '10s',
    summaryTrendStats: [
        'avg',
        'med',
        'p(95)',
        'p(99)',
        'max'
    ],
    thresholds: {
        student_list_failures: ['rate==0'],
        student_list_requests: ['count>0']
    }
};

function readToken(response) {
    if (response.status !== 200) {
        fail(`Authentication failed. HTTP ${response.status}`);
    }

    const token = response.json('accessToken');

    if (typeof token !== 'string' || !token) {
        fail('Missing access token');
    }

    return token;
}

function login() {
    const response = http.post(
        `${baseUrl}/api/auth/login`,
        JSON.stringify({
            email: __ENV.TEST_EMAIL,
            password: __ENV.TEST_PASSWORD
        }),
        {
            headers: {
                'Content-Type': 'application/json'
            }
        }
    );

    return readToken(response);
}

function selectInstitution(token) {
    if (!institutionId) {
        fail('Missing institution identifier');
    }

    const response = http.post(
        `${baseUrl}/api/me/institutions/${institutionId}/select`,
        null,
        {
            headers: {
                Authorization: `Bearer ${token}`
            }
        }
    );

    return readToken(response);
}

function loadStudents(token, page) {
    return http.get(
        `${baseUrl}/api/students?page=${page}&size=${pageSize}`,
        {
            headers: {
                Authorization: `Bearer ${token}`
            },
            tags: {
                name: 'GET /api/students'
            }
        }
    );
}

function readPage(response, expectedPage) {
    if (response.status !== 200) {
        return null;
    }

    try {
        const page = response.json();

        if (page?.page !== expectedPage) {
            return null;
        }

        if (!Array.isArray(page.content)) {
            return null;
        }

        if (!Number.isInteger(page.totalElements)) {
            return null;
        }

        const remaining = Math.max(
            page.totalElements - expectedPage * pageSize,
            0
        );

        const expectedSize = Math.min(pageSize, remaining);

        return page.content.length === expectedSize
            ? page
            : null;
    } catch {
        return null;
    }
}

export function setup() {
    const token = selectInstitution(login());

    const response = loadStudents(token, 0);
    const page = readPage(response, 0);

    if (!page) {
        fail(`Invalid student page. HTTP ${response.status}`);
    }

    if (page.totalElements < 10000) {
        fail('Expected at least 10000 students');
    }

    console.log(`Student count: ${page.totalElements}`);

    return {
        token,
        total: page.totalElements
    };
}

export default function run(data) {
    const pageNumber = Number(__ENV.PAGE_NUMBER || 0);

    const response = loadStudents(data.token, pageNumber);
    const page = readPage(response, pageNumber);

    const valid = page?.totalElements === data.total;

    listRequests.add(1);
    listFailures.add(!valid);

    if (valid) {
        listDuration.add(response.timings.duration);
    }

    sleep(0.5);
}