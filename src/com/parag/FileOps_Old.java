package com.parag;

import java.io.File;
import java.io.IOException;

import org.apache.commons.imaging.ImageReadException;
import org.apache.commons.imaging.Imaging;
import org.apache.commons.imaging.common.IImageMetadata;
import org.apache.commons.imaging.formats.jpeg.JpegImageMetadata;
import org.apache.commons.imaging.formats.tiff.TiffField;
import org.apache.commons.imaging.formats.tiff.constants.TiffTagConstants;

public class FileOps_Old {
	// values to set
	static String path = "D:\\Temp\\DCIM\\DCIM\\100NIKON\\New folder\\";
	static String startsWith = "";// "IMG_";

	public static void main(String[] argv) throws IOException {
		try {
			File folder = new File(path);
			File[] listOfFiles = folder.listFiles();
			File f;
			String fname;
			int yesCount = 0;
			int noCount = 0;
			for (int i = 0; i < listOfFiles.length; i++) {
				if (listOfFiles[i].isFile()) {
					f = new File(path + listOfFiles[i].getName());
					fname = f.getName();
					System.out.println("__________________________________________");
					System.out.println("Processing: " + fname);
					if (isToBeProcessed(fname)) {
						process(f);
						yesCount++;
					} else {
						noCount++;
					}
				}
			}
			System.out.println("\n__________________________________________");
			System.out.println(yesCount + " photos converted");
			System.out.println(noCount + " photos not converted");
		} catch (Exception e) {
			e.printStackTrace();
		}
	}

	private static void process(File f) throws ImageReadException, IOException {
		String fname = f.getName();
		// get all metadata stored in EXIF format (ie. from JPEG or TIFF).
		final IImageMetadata metadata = Imaging.getMetadata(f);

		if (metadata instanceof JpegImageMetadata) {
			final JpegImageMetadata jpegMetadata = (JpegImageMetadata) metadata;
			TiffField tiffField = jpegMetadata.findEXIFValueWithExactMatch(TiffTagConstants.TIFF_TAG_DATE_TIME);
			System.out.println("Before: " + fname);
			// sometimes date and time are not available, then ignore
			if(tiffField != null){
				String fnamemod = tiffField.getStringValue();
				fnamemod = format(fnamemod);
				System.out.println("To Be: " + fnamemod);
				File temp = new File(path + fnamemod + ".JPG");
				while (temp.exists()) {
					System.out.println("File exists: " + fnamemod);
					int lio = fnamemod.lastIndexOf("_");
					long sequence = Integer.parseInt(fnamemod.substring(lio + 1));
					sequence++;
					fnamemod = fnamemod.substring(0, lio + 1) + sequence;
					System.out.println("File to be checked: " + fnamemod);
					temp = new File(path + fnamemod + ".JPG");
				}
				System.out.println("Will become: " + temp.getName());
				boolean succeeded = f.renameTo(temp);
				System.out.println("Succeeded?: " + succeeded);	
			} else {
				System.err.println("Missing meta data for: " + fname);
			}
		}
	}

	static boolean isToBeProcessed(String fname) {
		boolean val = false;
		if (fname.startsWith("IMG_") && fname.length() > 12 && fname.charAt(12) == '_' && fname.charAt(19) == '.') {
			// if file name is already in required format no need to do anything
		} else {
			int lio = fname.lastIndexOf(".");
			if (lio > 0) {
				String ext = fname.substring(lio + 1);
				boolean isPhoto = ext.equalsIgnoreCase("jpg") || ext.equalsIgnoreCase("jpeg")
						|| ext.equalsIgnoreCase("gif") || ext.equalsIgnoreCase("png");
				System.out.println("ext: " + ext + " isphoto: " + isPhoto);
				val = fname != null && fname.startsWith(startsWith) && ext != null && isPhoto;
			}
		}
		return val;
	}

	static String format(String n) {
		n = n.replaceAll(":", "");
		n = n.replaceAll(" ", "_");
		n = "IMG_" + n;
		if (n.length() > 18) {
			System.out.println("before trimming: " + n);
			n = n.substring(0, 19);
			System.out.println("after trimming: " + n);
		}
		return n;
	}
}