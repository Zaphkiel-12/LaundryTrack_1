// OpenAPI 3 description of the 29 endpoints (SRS 5.2 and 7.3). Shown at /docs, raw JSON at /openapi.json.
// Postman: Import > http://localhost:3000/openapi.json
const str = (example) => ({ type: 'string', example });
const num = (example) => ({ type: 'number', example });
const int = (example) => ({ type: 'integer', example });
const date = { type: 'string', format: 'date', example: '2026-12-31' };
const items = {
  type: 'array',
  items: { type: 'object', required: ['service_id', 'quantity'], properties: { service_id: int(1), quantity: num(3.5) } },
};
const STATUS = ['Received', 'Washing', 'Drying', 'Folding', 'Ready for Pickup', 'Completed', 'Cancelled'];
const customer = { full_name: str('Maria Santos'), mobile_number: str('09171234567'), address: str('Binan') };
const page = { limit: int(50), offset: int(0) };

// [method, path, tag, summary, who, success code, { query, body, required }]
const ENDPOINTS = [
  ['post', '/auth/register', 'Auth', 'Create a customer account (FR-01)', 'Public', 201, {
    body: { ...customer, email: str('maria@example.com'), password: str('at-least-8-characters'), consent: { type: 'boolean', example: true } },
    required: ['full_name', 'email', 'password', 'consent'] }],
  ['post', '/auth/login', 'Auth', 'Log in; returns a JWT that lasts 8 hours (FR-02)', 'Public', 200, {
    body: { email: str('maria@example.com'), password: str('maria1234') }, required: ['email', 'password'] }],

  ['get', '/customers', 'Customers', 'List customers (FR-04, FR-07)', 'Admin or Staff', 200, { query: { search: str('maria'), ...page } }],
  ['post', '/customers', 'Customers', 'Add a walk-in customer (FR-03)', 'Admin or Staff', 201, { body: customer, required: ['full_name', 'mobile_number'] }],
  ['get', '/customers/{id}', 'Customers', 'View one customer and the order history (FR-04)', 'Admin or Staff, Customer (own)', 200, {}],
  ['patch', '/customers/{id}', 'Customers', 'Edit customer details (FR-05)', 'Admin or Staff', 200, { body: customer }],
  ['delete', '/customers/{id}', 'Customers', 'Deactivate a customer, soft delete (FR-06)', 'Admin or Staff', 200, {}],
  ['patch', '/customers/me', 'Customers', 'Edit my own profile (FR-05)', 'Customer', 200, { body: customer }],

  ['get', '/services', 'Services', 'List active services and prices (FR-09)', 'All users', 200, {}],
  ['post', '/services', 'Services', 'Add a service (FR-08)', 'Admin or Staff', 201, {
    body: { name: str('Wash, dry and fold'), unit: { type: 'string', enum: ['kg', 'piece'] }, price: num(45) }, required: ['name', 'unit', 'price'] }],
  ['patch', '/services/{id}', 'Services', 'Edit a service or its price (FR-10)', 'Admin or Staff', 200, {
    body: { name: str('Wash, dry and fold'), unit: { type: 'string', enum: ['kg', 'piece'] }, price: num(50) } }],
  ['delete', '/services/{id}', 'Services', 'Deactivate a service (FR-11)', 'Admin or Staff', 200, {}],

  ['get', '/orders', 'Orders', 'List orders: own for customers, all for staff (FR-14, FR-17)', 'All users', 200, {
    query: { status: { type: 'string', enum: STATUS }, search: str('LO-2026'), date, ...page } }],
  ['post', '/orders', 'Orders', 'Create an order. Staff must send customer_id (FR-12, FR-13)', 'All users', 201, {
    body: { customer_id: int(1), items, remarks: str('No bleach') }, required: ['items'] }],
  ['get', '/orders/{id}', 'Orders', 'View one order with items and status (FR-14)', 'Admin or Staff, Customer (own)', 200, {}],
  ['patch', '/orders/{id}', 'Orders', 'Edit items while the status is Received (FR-15)', 'Admin or Staff', 200, { body: { items, remarks: str('No bleach') } }],
  ['patch', '/orders/{id}/status', 'Orders', 'Move to the next status or cancel; triggers the SMS (FR-16, FR-18 to FR-20)', 'Admin or Staff (cancel: also the owner)', 200, {
    body: { status: { type: 'string', enum: STATUS }, reason: str('Needed only for Cancelled') }, required: ['status'] }],
  ['get', '/orders/{id}/history', 'Orders', 'View the status history (FR-19, FR-21)', 'Admin or Staff, Customer (own)', 200, {}],
  ['post', '/orders/{id}/payments', 'Payments', 'Record a cash payment (FR-22)', 'Admin or Staff', 201, {
    body: { amount: num(270), payment_date: date }, required: ['amount'] }],

  ['get', '/payments', 'Payments', 'List payments and total sales (FR-24, FR-26)', 'Admin or Staff, Customer (own)', 200, {
    query: { search: str('OR-2026'), from: date, to: date, ...page } }],
  ['patch', '/payments/{id}', 'Payments', 'Update the payment status with a reason (FR-23)', 'Admin or Staff', 200, {
    body: { status: { type: 'string', enum: ['Paid', 'Unpaid'] }, reason: str('Wrong order') }, required: ['status', 'reason'] }],
  ['get', '/payments/{id}/receipt', 'Payments', 'Get the receipt data (FR-25)', 'Admin or Staff, Customer (own)', 200, {}],

  ['get', '/inventory-items', 'Inventory', 'List items with current stock (FR-28, FR-31)', 'Admin or Staff', 200, { query: { lowStock: { type: 'boolean' } } }],
  ['post', '/inventory-items', 'Inventory', 'Add an inventory item (FR-27)', 'Admin or Staff', 201, {
    body: { name: str('Detergent'), unit: str('bottles'), quantity: num(18), reorder_level: num(5) }, required: ['name', 'unit'] }],
  ['patch', '/inventory-items/{id}', 'Inventory', 'Update the stock or item details (FR-29)', 'Admin or Staff', 200, {
    body: { name: str('Detergent'), unit: str('bottles'), quantity: num(20), reorder_level: num(5) } }],
  ['post', '/inventory-items/{id}/usages', 'Inventory', 'Record supply usage; deducts the stock (FR-30)', 'Admin or Staff', 201, {
    body: { quantity: num(2), usage_date: date }, required: ['quantity'] }],

  ['get', '/users/staff', 'Staff accounts', 'List staff accounts', 'Admin or Staff', 200, {}],
  ['post', '/users/staff', 'Staff accounts', 'Create a staff account', 'Admin or Staff', 201, {
    body: { full_name: str('Ana Reyes'), email: str('ana@example.com'), password: str('at-least-8-characters') }, required: ['full_name', 'email', 'password'] }],
  ['patch', '/users/{id}', 'Staff accounts', 'Deactivate, reactivate or reset a staff account', 'Admin or Staff', 200, {
    body: { is_active: { type: 'boolean' }, new_password: str('at-least-8-characters') } }],
];

const ERRORS = { 400: 'Invalid input', 401: 'Not logged in', 403: 'Not allowed', 404: 'Not found', 409: 'Conflict', 500: 'Server error' };
const paths = {};
for (const [method, path, tag, summary, who, ok, { query = {}, body, required }] of ENDPOINTS) {
  const isPublic = who === 'Public';
  const parameters = Object.entries(query).map(([name, schema]) => ({ name, in: 'query', schema }));
  if (path.includes('{id}')) parameters.unshift({ name: 'id', in: 'path', required: true, schema: { type: 'integer' } });
  const errorCodes = Object.keys(ERRORS).filter((c) => !(isPublic && (c === '403' || c === '404')));
  (paths[path] ??= {})[method] = {
    tags: [tag],
    summary,
    description: `Access: ${who}`,
    ...(isPublic ? { security: [] } : {}),
    parameters,
    ...(body ? { requestBody: { required: true, content: { 'application/json': { schema: { type: 'object', required, properties: body } } } } } : {}),
    responses: {
      [ok]: { description: 'Success' },
      ...Object.fromEntries(errorCodes.map((c) => [c, {
        description: ERRORS[c],
        content: { 'application/json': { schema: { $ref: '#/components/schemas/Error' } } },
      }])),
    },
  };
}

module.exports = {
  openapi: '3.0.3',
  info: { title: 'LaundryTrack API', version: '1.0.0', description: 'Log in first, then press Authorize and paste the token.' },
  servers: [{ url: '/api/v1' }],
  security: [{ bearerAuth: [] }],
  paths,
  components: {
    securitySchemes: { bearerAuth: { type: 'http', scheme: 'bearer', bearerFormat: 'JWT' } },
    schemas: {
      Error: {
        type: 'object',
        properties: { error: { type: 'object', properties: { code: str('NOT_FOUND'), message: str('Order not found') } } },
      },
    },
  },
};
