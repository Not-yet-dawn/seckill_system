import { createRouter, createWebHistory } from 'vue-router';

const routes = [
    {
        path: '/login',
        name: 'Login',
        component: () => import('../views/Login.vue')
    },
    {
        path: '/',
        name: 'Home',
        component: () => import('../views/Home.vue'),
        redirect: '/goods',
        children: [
            {
                path: 'goods',
                name: 'GoodsList',
                component: () => import('../views/GoodsList.vue')
            },
            {
                path: 'goods/:id',
                name: 'GoodsDetail',
                component: () => import('../views/GoodsDetail.vue')
            },
            {
                path: 'orders',
                name: 'OrderList',
                component: () => import('../views/OrderList.vue')
            },
            {
                path: 'payment/:orderNo',
                name: 'Payment',
                component: () => import('../views/Payment.vue')
            }
        ]
    }
];

const router = createRouter({
    history: createWebHistory(),
    routes
});

// 路由守卫
router.beforeEach((to, from, next) => {
    const token = localStorage.getItem('token');
    if (to.path !== '/login' && !token) {
        next('/login');
    } else {
        next();
    }
});

export default router;
