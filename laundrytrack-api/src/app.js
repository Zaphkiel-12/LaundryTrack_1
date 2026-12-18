const express = require('express');
const helmet = require('helmet');
const cors = require('cors');
const swaggerUi = require('swagger-ui-express');
const { authenticate } = require('./middleware/auth');
const { notFound, errorHandler } = require('./middleware/errors');

const app = express();
app.use(helmet());
app.use(cors());
app.use(express.json({ limit: '100kb' }));

const openapi = require('./openapi');
app.get('/openapi.json', (req, res) => res.json(openapi));
app.use('/docs', swaggerUi.serve, swaggerUi.setup(openapi));
app.get('/health', (req, res) => res.json({ status: 'ok' }));

const v1 = express.Router();
v1.use('/auth', require('./routes/auth'));        // public
v1.use(authenticate);                             // everything below needs a JWT (NFR-04)
v1.use('/customers', require('./routes/customers'));
v1.use('/services', require('./routes/services'));
v1.use('/orders', require('./routes/orders'));
v1.use('/payments', require('./routes/payments'));
v1.use('/inventory-items', require('./routes/inventory'));
v1.use('/users', require('./routes/users'));
app.use('/api/v1', v1);

app.use(notFound);
app.use(errorHandler);

module.exports = app;
