const express = require("express");

const app = express();
const port = 3000;

app.get("/", (request, response) => {
  response.send("Hello from VS Code for Android");
});

app.listen(port, () => {
  console.log("server ready on port " + port);
});