import axios from 'axios';
import { ElMessage } from 'element-plus';

const request = axios.create({
    baseURL: '/api',
    timeout: 10000
});

// 请求拦截器
request.interceptors.request.use(
    config => {
        const token = localStorage.getItem('token');
        if (token) {
            config.headers['Authorization'] = `Bearer ${token}`;
        }
        return config;
    },
    error => {
        return Promise.reject(error);
    }
);

// 响应拦截器
request.interceptors.response.use(
    response => {
        console.log('Response from server:', response.config.url, response.data);
        const res = response.data;
        if (res.code !== 200) {
            ElMessage.error(res.msg || res.message || 'Error');
            if (res.code === 401) {
                // Token 过期或无效
                localStorage.removeItem('token');
                window.location.href = '/login';
            }
            return Promise.reject(new Error(res.message || 'Error'));
        }
        return res;
    },
    error => {
        console.error('Request error:', error.config?.url, error.response?.status, error.response?.data);
        if (error.response && error.response.status === 401) {
            ElMessage.error('未登录或登录已过期，请重新登录');
            localStorage.removeItem('token');
            // 避免在登录页无限循环重定向
            if (!window.location.pathname.includes('/login')) {
                window.location.href = '/login';
            }
        } else {
            ElMessage.error(error.response?.data?.msg || error.message || 'Network Error');
        }
        return Promise.reject(error);
    }
);

export default request;
