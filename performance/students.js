import http from 'k6/http';
import {fail, sleep} from 'k6';
import {Counter, Rate, Trend} from 'k6/metrics';

const baseUrl = 'http://127.0.0.1:' + (__ENV.WEB_PORT || '8088');
const studentsUrl = baseUrl + '/api/students?page=0&size=20';
const listDuration = new Trend('student_list_duration', true);
const listFailures = new Rate('student_list_failures');
const listRequests = new Counter('student_list_requests');

export const options = {
    vus: Number(__ENV.VUS || 1),
    duration: __ENV.DURATION || '10s',
    summaryTrendStats: ['avg', 'med', 'p(95)', 'p(99)', 'max'],
    thresholds: {
        student_list_failures: ['rate==0'],
        student_list_requests: ['count>0']
    }
};

function login() {
    const credentials = {
        email: __ENV.TEST_EMAIL,
        password: __ENV.TEST_PASSWORD
    };

    const response = http.post(
        baseUrl + '/api/auth/login',
        JSON.stringify(credentials),
        {headers: {'Content-Type': 'application/json'}}
    );

    if (response.status !== 200) {
        fail('Login failed. HTTP ' + response.status);
    }

    const token = response.json('accessToken');

    if (typeof token !== 'string' || !token) {
        fail('Missing access token.');
    }

    return token;
}

function loadStudents(token) {
    return http.get(studentsUrl, {
        headers: {Authorization: 'Bearer ' + token}
    });
}

function readPage(response) {
    if (response.status !== 200) {
        return null;
    }

    try {
        const page = response.json();

        if (page?.page !== 0 || !Array.isArray(page.content)) {
            return null;
        }

        if (!Number.isInteger(page.totalElements) || page.totalElements < 0) {
            return null;
        }

        return page.content.length === Math.min(page.totalElements, 20) ? page : null;
    } catch {
        return null;
    }
}

export function setup() {
    const token = login();
    const response = loadStudents(token);
    const page = readPage(response);

    if (!page) {
        fail('Invalid student page. HTTP ' + response.status);
    }

    console.log('Student count: ' + page.totalElements);
    return {token, total: page.totalElements};
}

export default function run(data) {
    const response = loadStudents(data.token);
    const page = readPage(response);

    listRequests.add(1);
    listFailures.add(page?.totalElements !== data.total);

    if (page?.totalElements === data.total) {
        listDuration.add(response.timings.duration);
    }

    sleep(0.5);
}