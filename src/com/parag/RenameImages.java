package com.parag;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

import org.apache.commons.imaging.ImageReadException;
import org.apache.commons.imaging.Imaging;
import org.apache.commons.imaging.common.IImageMetadata;
import org.apache.commons.imaging.formats.jpeg.JpegImageMetadata;
import org.apache.commons.imaging.formats.tiff.TiffField;
import org.apache.commons.imaging.formats.tiff.constants.ExifTagConstants;
import org.apache.commons.imaging.formats.tiff.constants.TiffTagConstants;

public class RenameImages {
	// Values to set
	static String path = "D:\\Temp\\DCIM\\DCIM\\100NIKON\\";
	static String startsWith = ""; // e.g., "IMG_"

	private static final DateTimeFormatter EXIF_FORMATTER = DateTimeFormatter.ofPattern("yyyy:MM:dd HH:mm:ss");
	private static final DateTimeFormatter OUTPUT_FORMATTER = DateTimeFormatter.ofPattern("'IMG_'yyyyMMdd_HHmmss");

	public static void main(String[] argv) {
		File folder = new File(path);
		if (!folder.exists() || !folder.isDirectory()) {
			System.err.println("Invalid directory path: " + path);
			return;
		}

		File[] listOfFiles = folder.listFiles();
		if (listOfFiles == null) {
			System.err.println("Unable to read files in directory: " + path);
			return;
		}

		int yesCount = 0;
		int noCount = 0;

		for (File file : listOfFiles) {
			if (file.isFile()) {
				String fname = file.getName();
				System.out.println("__________________________________________");
				System.out.println("Processing: " + fname);

				if (isToBeProcessed(fname)) {
					try {
						if (process(file)) {
							yesCount++;
						} else {
							noCount++;
						}
					} catch (Exception e) {
						System.err.println("Error processing " + fname + ": " + e.getMessage());
						noCount++;
					}
				} else {
					System.out.println("Skipped (already formatted or unsupported type).");
					noCount++;
				}
			}
		}

		System.out.println("\n__________________________________________");
		System.out.println(yesCount + " photos converted");
		System.out.println(noCount + " photos not converted");
	}

	private static boolean process(File f) throws IOException {
		String fname = f.getName();
		String ext = getExtension(fname).toUpperCase();
		LocalDateTime captureDate = getBestAvailableDate(f);

		if (captureDate == null) {
			System.err.println("Could not determine any valid date for: " + fname);
			return false;
		}

		String baseName = captureDate.format(OUTPUT_FORMATTER);
		File parentDir = f.getParentFile();
		File targetFile = new File(parentDir, baseName + "." + ext);

		// Handle duplicate timestamps by appending _1, _2, etc.
		int sequence = 1;
		while (targetFile.exists()) {
			// If the file already resolves to itself, skip renaming
			if (targetFile.getAbsolutePath().equalsIgnoreCase(f.getAbsolutePath())) {
				System.out.println("File already has the target name.");
				return false;
			}
			System.out.println("File exists: " + targetFile.getName());
			targetFile = new File(parentDir, baseName + "_" + sequence + "." + ext);
			sequence++;
		}

		System.out.println("Before: " + fname);
		System.out.println("Will become: " + targetFile.getName());

		Files.move(f.toPath(), targetFile.toPath());
		System.out.println("Succeeded?: true");
		return true;
	}

	private static LocalDateTime getBestAvailableDate(File f) throws IOException {
		// 1 & 2. Try EXIF metadata (Date Taken -> EXIF Date Modified)
		try {
			IImageMetadata metadata = Imaging.getMetadata(f);
			if (metadata instanceof JpegImageMetadata) {
				JpegImageMetadata jpegMetadata = (JpegImageMetadata) metadata;

				// Priority 1: Date/Time Original (Date Taken)
				LocalDateTime dateTaken = extractExifDate(jpegMetadata, ExifTagConstants.EXIF_TAG_DATE_TIME_ORIGINAL);
				if (dateTaken != null) {
					System.out.println("Source: EXIF Date Taken");
					return dateTaken;
				}

				// Priority 2: TIFF Date/Time (EXIF Date Modified)
				LocalDateTime exifModified = extractExifDate(jpegMetadata, TiffTagConstants.TIFF_TAG_DATE_TIME);
				if (exifModified != null) {
					System.out.println("Source: EXIF Date Modified");
					return exifModified;
				}
			}
		} catch (ImageReadException | IOException e) {
			System.out.println("No readable EXIF metadata found, falling back to file attributes.");
		}

		// Priority 3: File system attributes (earliest of Date Modified or Date Created)
		Path filePath = f.toPath();
		BasicFileAttributes attrs = Files.readAttributes(filePath, BasicFileAttributes.class);
		Instant modifiedInstant = attrs.lastModifiedTime().toInstant();
		Instant createdInstant = attrs.creationTime().toInstant();

		Instant earliest = modifiedInstant.isBefore(createdInstant) ? modifiedInstant : createdInstant;
		System.out.println("Source: File System Timestamp (" + (earliest.equals(modifiedInstant) ? "Modified" : "Created") + ")");

		return LocalDateTime.ofInstant(earliest, ZoneId.systemDefault());
	}

	private static LocalDateTime extractExifDate(JpegImageMetadata metadata, org.apache.commons.imaging.formats.tiff.taginfos.TagInfoAscii tag) {
		try {
			TiffField field = metadata.findEXIFValueWithExactMatch(tag);
			if (field != null) {
				String dateStr = field.getStringValue();
				if (dateStr != null && !dateStr.trim().isEmpty()) {
					// Trim in case there are trailing null characters or spaces
					String cleanDate = dateStr.trim().substring(0, Math.min(dateStr.trim().length(), 19));
					return LocalDateTime.parse(cleanDate, EXIF_FORMATTER);
				}
			}
		} catch (ImageReadException | DateTimeParseException e) {
			// Ignore malformed EXIF date strings and allow fallback
		}
		return null;
	}

	static boolean isToBeProcessed(String fname) {
		if (fname == null || !fname.startsWith(startsWith)) {
			return false;
		}

		// Regex matches IMG_YYYYMMDD_HHMMSS.ext or IMG_YYYYMMDD_HHMMSS_1.ext
		if (fname.matches("^IMG_\\d{8}_\\d{6}(_\\d+)?\\.[a-zA-Z0-9]+$")) {
			return false;
		}

		String ext = getExtension(fname);
		boolean isPhoto = ext.equalsIgnoreCase("jpg") || ext.equalsIgnoreCase("jpeg")
				|| ext.equalsIgnoreCase("gif") || ext.equalsIgnoreCase("png");

		System.out.println("ext: " + ext + " isphoto: " + isPhoto);
		return isPhoto;
	}

	private static String getExtension(String fname) {
		int lio = fname.lastIndexOf('.');
		if (lio > 0 && lio < fname.length() - 1) {
			return fname.substring(lio + 1);
		}
		return "";
	}
}
