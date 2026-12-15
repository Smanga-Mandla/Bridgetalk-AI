
const WebSocket = require("ws");

const conversationId = process.argv[2];
const role = process.argv[3];

if (!conversationId || !["VISITOR", "CONSULTANT"].includes(role)) {
    console.error(
        "Usage: node websocket-client.js <conversationId> <VISITOR|CONSULTANT>"
    );
    process.exit(1);
}

const url = `ws://localhost:8082/ws/conversations/${conversationId}`;
const ws = new WebSocket(url);

ws.on("open", () => {
    console.log(`${role} connected to BridgeTalk.`);
    console.log("Type a message and press Enter.");

    process.stdin.setEncoding("utf8");

    process.stdin.on("data", (input) => {
        const message = input.trim();

        if (!message) return;

        ws.send(JSON.stringify({
            conversationId,
            senderRole: role,
            message
        }));

        console.log("Sent:", message);
    });
});

ws.on("message", (data) => {
    console.log("RECEIVED:", data.toString());
});

ws.on("close", (code, reason) => {
    console.log(`Disconnected. Code: ${code}, Reason: ${reason.toString()}`);
});

ws.on("error", (error) => {
    console.error("WebSocket error:", error.message);
});
