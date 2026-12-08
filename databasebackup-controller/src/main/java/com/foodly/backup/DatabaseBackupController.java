package com.foodly.backup;

import io.fabric8.kubernetes.api.model.GenericKubernetesResource;
import io.fabric8.kubernetes.api.model.OwnerReference;
import io.fabric8.kubernetes.api.model.OwnerReferenceBuilder;
import io.fabric8.kubernetes.api.model.ObjectMetaBuilder;
import io.fabric8.kubernetes.api.model.Secret;
import io.fabric8.kubernetes.api.model.batch.v1.CronJob;
import io.fabric8.kubernetes.api.model.batch.v1.CronJobBuilder;
import io.fabric8.kubernetes.client.KubernetesClient;
import io.fabric8.kubernetes.client.KubernetesClientBuilder;
import io.fabric8.kubernetes.client.Watch;
import io.fabric8.kubernetes.client.Watcher;
import io.fabric8.kubernetes.client.WatcherException;

import java.util.ArrayDeque;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

public class DatabaseBackupController {

	private static final String GROUP = "backup.example.com";
	private static final String VERSION = "v1alpha1";
	private static final String RESOURCE = "DatabaseBackup";

	public static void main(String[] args) throws Exception {
		String namespace = env("CONTROLLER_NAMESPACE", "demo");
		String postgresImage = env("POSTGRES_IMAGE", "postgres:17-alpine");

		try (KubernetesClient client = new KubernetesClientBuilder().build()) {
			Queue<String> reconcileQueue = new ArrayDeque<>();
			AtomicBoolean running = new AtomicBoolean(true);
			ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();

			Runnable reconcile = () -> reconcileAll(client, namespace, postgresImage, reconcileQueue);
			Watch[] watchRef = new Watch[1];

			Watcher<GenericKubernetesResource> watcher = new Watcher<>() {
				@Override
				public void eventReceived(Action action, GenericKubernetesResource resource) {
					String name = resource.getMetadata().getName();
					reconcileQueue.offer(namespace + "/" + name);
					System.out.printf("WATCH %s %s/%s%n", action, namespace, name);
				}

				@Override
				public void onClose(WatcherException error) {
					System.err.println("Watch closed: " + (error == null ? "normal close" : error.getMessage()));
					if (running.get()) {
						scheduler.schedule(() -> {
							try {
								watchRef[0] = openWatch(client, namespace, reconcileQueue, watchRef);
							}
							catch (Exception exception) {
								System.err.println("Watch reconnect failed: " + exception.getMessage());
							}
						}, 2, TimeUnit.SECONDS);
					}
				}
			};

			Runtime.getRuntime().addShutdownHook(new Thread(() -> {
				running.set(false);
				if (watchRef[0] != null) watchRef[0].close();
				scheduler.shutdownNow();
			}));

			reconcile.run();
			watchRef[0] = openWatch(client, namespace, reconcileQueue, watchRef, watcher);

			scheduler.scheduleAtFixedRate(reconcile, 30, 30, TimeUnit.SECONDS);
			scheduler.scheduleAtFixedRate(() -> {
				while (!reconcileQueue.isEmpty()) {
					String key = reconcileQueue.poll();
					String name = key.substring(key.indexOf('/') + 1);
					reconcileOne(client, namespace, postgresImage, name);
				}
			}, 1, 1, TimeUnit.SECONDS);

			while (running.get()) {
				Thread.sleep(1000);
			}
		}
	}

	private static Watch openWatch(KubernetesClient client, String namespace,
			Queue<String> reconcileQueue, Watch[] watchRef) {
		return openWatch(client, namespace, reconcileQueue, watchRef, null);
	}

	private static Watch openWatch(KubernetesClient client, String namespace,
			Queue<String> reconcileQueue, Watch[] watchRef,
			Watcher<GenericKubernetesResource> providedWatcher) {
		var backups = client.genericKubernetesResources(GROUP + "/" + VERSION, RESOURCE).inNamespace(namespace);
		var snapshot = backups.list();

		snapshot.getItems().forEach(resource -> {
			String name = resource.getMetadata().getName();
			reconcileQueue.offer(namespace + "/" + name);
			System.out.printf("INITIAL %s/%s%n", namespace, name);
		});

		var watcher = providedWatcher;
		if (watcher == null) {
			watcher = new Watcher<>() {
				@Override
				public void eventReceived(Action action, GenericKubernetesResource resource) {
					reconcileQueue.offer(namespace + "/" + resource.getMetadata().getName());
				}

				@Override
				public void onClose(WatcherException error) {
					System.err.println("Watch closed: " + (error == null ? "normal close" : error.getMessage()));
				}
			};
		}

		return backups.withResourceVersion(snapshot.getMetadata().getResourceVersion()).watch(watcher);
	}

	private static void reconcileAll(KubernetesClient client, String namespace,
			String postgresImage, Queue<String> reconcileQueue) {
		var resources = client.genericKubernetesResources(GROUP + "/" + VERSION, RESOURCE)
			.inNamespace(namespace).list().getItems();
		resources.forEach(resource -> reconcileQueue.offer(namespace + "/" + resource.getMetadata().getName()));
	}

	private static void reconcileOne(KubernetesClient client, String namespace,
			String postgresImage, String name) {
		var backups = client.genericKubernetesResources(GROUP + "/" + VERSION, RESOURCE).inNamespace(namespace);
		GenericKubernetesResource backup;
		try {
			backup = backups.withName(name).get();
		}
		catch (Exception exception) {
			System.err.println("Failed to read DatabaseBackup " + namespace + "/" + name + ": " + exception.getMessage());
			return;
		}
		if (backup == null) return;

		Map<String, Object> spec = (Map<String, Object>) backup.getAdditionalProperties().get("spec");
		if (spec == null) return;

		String schedule = requiredSpec(spec, "schedule", name);
		String timeZone = String.valueOf(spec.getOrDefault("timeZone", "Etc/UTC"));
		String connectionSecretName = requiredSpec(spec, "connectionSecretName", name);
		String backupPVCName = requiredSpec(spec, "backupPVCName", name);
		String uid = backup.getMetadata().getUid();

		var cronJobs = client.batch().v1().cronjobs().inNamespace(namespace);
		CronJob existing = cronJobs.withName(name).get();

		OwnerReference owner = new OwnerReferenceBuilder()
			.withApiVersion(GROUP + "/" + VERSION)
			.withKind("DatabaseBackup")
			.withName(name)
			.withUid(uid)
			.withController(true)
			.withBlockOwnerDeletion(true)
			.build();
		CronJob desired = buildCronJob(namespace, name, uid, owner, schedule, timeZone,
			connectionSecretName, backupPVCName, postgresImage);

		if (existing == null) {
			try {
				cronJobs.resource(desired).create();
				System.out.printf("CREATED CronJob %s/%s schedule=%s tz=%s%n", namespace, name, schedule, timeZone);
			}
			catch (Exception exception) {
				System.err.println("Conflict creating CronJob " + namespace + "/" + name + ": " + exception.getMessage());
			}
			return;
		}

		boolean hasThisOwner = existing.getMetadata().getOwnerReferences() != null &&
			existing.getMetadata().getOwnerReferences().stream().anyMatch(ref ->
					"DatabaseBackup".equals(ref.getKind()) && name.equals(ref.getName()) && uid.equals(ref.getUid()));

		if (!hasThisOwner) {
			boolean isControlledByAny = existing.getMetadata().getOwnerReferences() != null &&
				existing.getMetadata().getOwnerReferences().stream().anyMatch(ref ->
						ref.getController() != null && ref.getController());
			if (isControlledByAny) {
				System.err.printf("CONFLICT CronJob %s/%s is controlled by another owner%n", namespace, name);
				return;
			}
		}

		if (!managedFieldsEqual(existing, desired)) {
			desired.getMetadata().setResourceVersion(existing.getMetadata().getResourceVersion());
			cronJobs.resource(desired).update();
			System.out.printf("UPDATED CronJob %s/%s schedule=%s tz=%s%n", namespace, name, schedule, timeZone);
		}
	}

	private static CronJob buildCronJob(String namespace, String name, String uid,
			OwnerReference owner, String schedule, String timeZone,
			String connectionSecretName, String backupPVCName, String postgresImage) {
		String script = "set -eu; " +
				"mkdir -p /backups; " +
				"TMP=/tmp/backup-$$.dump; " +
				"if pg_dump -Fc --file=\"$TMP\"; then " +
				"FILE=/backups/${PGDATABASE}-$(date -u +%Y%m%dT%H%M%SZ)-$$.dump; " +
				"mv \"$TMP\" \"$FILE\"; echo \"Backup archive: $FILE\"; " +
				"else rm -f \"$TMP\"; echo \"pg_dump failed\" >&2; exit 1; fi";

		return new CronJobBuilder()
			.withApiVersion("batch/v1")
			.withKind("CronJob")
			.withMetadata(new ObjectMetaBuilder()
				.withName(name)
				.withNamespace(namespace)
				.addToOwnerReferences(owner)
				.build())
			.withNewSpec()
				.withSchedule(schedule)
				.withTimeZone(timeZone)
				.withConcurrencyPolicy("Forbid")
				.withNewJobTemplate()
					.withNewSpec()
						.withNewTemplate()
							.withNewSpec()
								.withRestartPolicy("Never")
								.addNewContainer()
									.withName("postgres-backup")
									.withImage(postgresImage)
									.withCommand("/bin/sh", "-c")
									.withArgs(script)
									.addNewEnvFrom()
										.withNewSecretRef().withName(connectionSecretName).endSecretRef()
									.endEnvFrom()
									.addNewVolumeMount().withName("backups").withMountPath("/backups").endVolumeMount()
								.endContainer()
								.addNewVolume()
									.withName("backups")
									.withNewPersistentVolumeClaim().withClaimName(backupPVCName).endPersistentVolumeClaim()
								.endVolume()
							.endSpec()
						.endTemplate()
					.endSpec()
				.endJobTemplate()
			.endSpec()
			.build();
	}

	private static boolean managedFieldsEqual(CronJob existing, CronJob desired) {
		try {
			var es = existing.getSpec();
			var ds = desired.getSpec();
			if (!es.getSchedule().equals(ds.getSchedule()) ||
					!String.valueOf(es.getTimeZone()).equals(String.valueOf(ds.getTimeZone())) ||
					!es.getConcurrencyPolicy().equals(ds.getConcurrencyPolicy())) return false;

			var ec = es.getJobTemplate().getSpec().getTemplate().getSpec();
			var dc = ds.getJobTemplate().getSpec().getTemplate().getSpec();
			if (!ec.getContainers().get(0).getImage().equals(dc.getContainers().get(0).getImage())) return false;
			if (!ec.getContainers().get(0).getArgs().equals(dc.getContainers().get(0).getArgs())) return false;
			if (!ec.getVolumes().get(0).getPersistentVolumeClaim().getClaimName()
					.equals(dc.getVolumes().get(0).getPersistentVolumeClaim().getClaimName())) return false;
			if (!ec.getContainers().get(0).getEnvFrom().get(0).getSecretRef().getName()
					.equals(dc.getContainers().get(0).getEnvFrom().get(0).getSecretRef().getName())) return false;
			return true;
		}
		catch (Exception exception) {
			return false;
		}
	}

	private static String requiredSpec(Map<String, Object> spec, String key, String backupName) {
		Object value = spec.get(key);
		if (!(value instanceof String) || ((String) value).trim().isEmpty()) {
			throw new IllegalArgumentException("DatabaseBackup " + backupName + " has invalid spec." + key);
		}
		return ((String) value).trim();
	}

	private static String env(String name, String defaultValue) {
		String value = System.getenv(name);
		return value == null || value.isBlank() ? defaultValue : value;
	}
}
