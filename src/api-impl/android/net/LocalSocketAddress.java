package android.net;

import java.nio.charset.StandardCharsets;

public class LocalSocketAddress {

	public enum Namespace {
		ABSTRACT,
		RESERVED,
		FILESYSTEM
	}

	private final String name;
	private final Namespace namespace;
	private final byte[] finiteLengthName;

	public LocalSocketAddress(String name) {
		this(name, Namespace.ABSTRACT);
	}

	public LocalSocketAddress(String name, Namespace namespace) {
		this.name = name;
		this.namespace = namespace != null ? namespace : Namespace.ABSTRACT;
		this.finiteLengthName = name != null
			? name.getBytes(StandardCharsets.UTF_8) : null;
	}

	LocalSocketAddress(byte[] name, Namespace namespace) {
		this.finiteLengthName = name != null ? name.clone() : null;
		this.name = name != null
			? new String(name, StandardCharsets.UTF_8) : null;
		this.namespace = namespace != null ? namespace : Namespace.ABSTRACT;
	}

	public String getName() {
		return name;
	}

	public Namespace getNamespace() {
		return namespace;
	}

	byte[] getFiniteLengthName() {
		return finiteLengthName != null ? finiteLengthName.clone() : null;
	}
}
