package attendance.model;

import java.io.Serializable;

public class FaceHash implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private double[] featureVector;

    public FaceHash(double[] featureVector) {
        this.featureVector = featureVector;
    }

    public double[] getFeatureVector() {
        return featureVector;
    }

    /**
     * Calculates cosine similarity between this face hash and another.
     * @param other The other face hash to compare against
     * @return similarity score between 0.0 and 1.0
     */
    public double compare(FaceHash other) {
        if (this.featureVector == null || other.featureVector == null || 
            this.featureVector.length != other.featureVector.length) {
            return 0.0;
        }

        double dotProduct = 0.0;
        double normA = 0.0;
        double normB = 0.0;

        for (int i = 0; i < featureVector.length; i++) {
            dotProduct += this.featureVector[i] * other.featureVector[i];
            normA += Math.pow(this.featureVector[i], 2);
            normB += Math.pow(other.featureVector[i], 2);
        }

        if (normA == 0 || normB == 0) return 0.0;

        return dotProduct / (Math.sqrt(normA) * Math.sqrt(normB));
    }
}
