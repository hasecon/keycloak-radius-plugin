const express = require('express');
const handlebars = require('handlebars');
const viewEngine = require('../lib/view-engine');
const {accessRequest} = require('../lib/radius-client');
const path = require('path');
const bodyParser = require('body-parser');

const app = express();

app.use(bodyParser.urlencoded({extended: true}));

app.engine('hbs', viewEngine(handlebars));
app.set('view engine', 'hbs');

app.set('views', path.join(__dirname, 'views'));

function renderUI(request, response, status) {
    response.render('home', {
        status,
    })
}

app.post('/', (request, response) => {
    accessRequest({
        secret: request.body.secret,
        userName: request.body.userName,
        password: request.body.password,
        nasIp: request.body.nasIp,
        realm: request.body.realm,
        retries: 1,
    }).then((result) => {
        console.log('result', result.code);
        renderUI(request, response, result.code === 'Access-Accept' ? 'SUCCESS' : 'REJECT');
    }).catch((error) => {
        console.log('error', error.message);
        renderUI(request, response, error.message);
    });
});


app.get('/', (request, response) => {
    renderUI(request, response, "<<==");
});

app.listen(3001, ()=>{
    console.log("open http://localhost:3001");
});

