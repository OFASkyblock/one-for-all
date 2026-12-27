package settingshub.core;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.zip.GZIPInputStream;

/** Reads a public web address. Blocks, so only call it from a background thread. Sends nothing about you. */
public final class Web {
	private Web() {}

	/** @param max gives up when the answer is bigger than this many bytes */
	public static String get(String url, int max) throws IOException, InterruptedException {
		try (HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10))
				.followRedirects(HttpClient.Redirect.NORMAL).build()) {
			HttpRequest request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(30))
					.header("User-Agent", "one-for-all-mod").header("Accept", "application/json").header("Accept-Encoding", "gzip").build();
			HttpResponse<InputStream> answer = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
			try (InputStream raw = answer.body()) {
				if (answer.statusCode() != 200) throw new IOException("answered " + answer.statusCode());
				boolean zipped = answer.headers().firstValue("Content-Encoding").orElse("").equalsIgnoreCase("gzip");
				InputStream in = zipped ? new GZIPInputStream(raw) : raw;
				byte[] body = in.readNBytes(max + 1);
				if (body.length > max) throw new IOException("the answer is too big");
				return new String(body, StandardCharsets.UTF_8);
			}
		}
	}

	/** Runs something in the background without keeping the game open. */
	public static void background(String name, Runnable task) {
		Thread thread = new Thread(task, name);
		thread.setDaemon(true);
		thread.start();
	}
}
